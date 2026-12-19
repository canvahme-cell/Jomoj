package top.niunaijun.blackbox.fake.delegate;

import android.content.IIntentReceiver;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;

import android.app.ActivityManager;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import black.android.content.BRIIntentReceiver;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.proxy.record.ProxyBroadcastRecord;

/**
 * Created by Milk on 4/2/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class InnerReceiverDelegate extends IIntentReceiver.Stub {
    public static final String TAG = "InnerReceiverDelegate";

    private static final Map<IBinder, InnerReceiverDelegate> sInnerReceiverDelegate = new HashMap<>();
    /*
     * Jomoj: held strongly. The app's ReceiverDispatcher now points at this delegate instead of
     * its own InnerReceiver, so a weak reference let the InnerReceiver be garbage collected; the
     * next ordered broadcast (e.g. SCREEN_OFF) was then never finished and the system killed the
     * clone's process with a broadcast ANR. Released in unregisterReceiver.
     */
    private final IIntentReceiver mIntentReceiver;

    private InnerReceiverDelegate(IIntentReceiver iIntentReceiver) {
        this.mIntentReceiver = iIntentReceiver;
    }

    /**
     * The token the system knows for a receiver. Apps finish broadcasts and unregister with their
     * own InnerReceiver (Android 14+ no longer goes through the replaced dispatcher field), but
     * the system only knows this delegate; without the swap, ordered broadcasts never finish.
     */
    public static synchronized Object systemReceiver(Object receiver) {
        if (receiver instanceof InnerReceiverDelegate) return receiver;
        IBinder b = receiver instanceof IBinder ? (IBinder) receiver
                : receiver instanceof IIntentReceiver ? ((IIntentReceiver) receiver).asBinder() : null;
        if (b == null) return receiver;
        InnerReceiverDelegate d = sInnerReceiverDelegate.get(b);
        if (d == null) return receiver;
        return receiver instanceof IIntentReceiver ? d : d.asBinder();
    }

    /** Forget the delegate of an unregistered receiver ([receiver] is what the app registered). */
    public static synchronized void remove(Object receiver) {
        if (!(receiver instanceof IIntentReceiver)) return;
        IBinder binder = ((IIntentReceiver) receiver).asBinder();
        sInnerReceiverDelegate.remove(binder);
        sInnerReceiverDelegate.values().removeIf(d -> d == receiver || d.asBinder() == binder);
    }

    public static synchronized InnerReceiverDelegate getDelegate(IBinder iBinder) {
        return sInnerReceiverDelegate.get(iBinder);
    }

    public static synchronized IIntentReceiver createProxy(IIntentReceiver base) {
        if (base instanceof InnerReceiverDelegate) {
            return base;
        }
        final IBinder iBinder = base.asBinder();
        InnerReceiverDelegate delegate = sInnerReceiverDelegate.get(iBinder);
        if (delegate == null) {
            try {
                iBinder.linkToDeath(new DeathRecipient() {
                    @Override
                    public void binderDied() {
                        sInnerReceiverDelegate.remove(iBinder);
                        iBinder.unlinkToDeath(this, 0);
                    }
                }, 0);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
            delegate = new InnerReceiverDelegate(base);
            sInnerReceiverDelegate.put(iBinder, delegate);
        }
        return delegate;
    }

    @Override
    public void performReceive(Intent intent, int resultCode, String data, Bundle extras, boolean ordered, boolean sticky, int sendingUser) throws RemoteException {
        /*
         * Jomoj: system broadcasts ("android.*") need no result from apps. On Android 14+ the system
         * also waits for a finish on some that are not marked ordered (SCREEN_ON / SCREEN_OFF are
         * sent with a result callback), but it passes that "must finish" hint only to the app's own
         * InnerReceiver, never to this delegate; the app then never finishes and the system kills
         * the clone with a broadcast ANR whenever the screen turns on or off. So finish them here
         * at once and hand them to the app as plain broadcasts. A finish the system did not wait
         * for is ignored by it.
         */
        if (intent != null && intent.getAction() != null && intent.getAction().startsWith("android.")) {
            finish(intent, resultCode, data, extras);
            ordered = false;
        }
        try {
            intent.setExtrasClassLoader(BActivityThread.getApplication().getClassLoader());
            ProxyBroadcastRecord proxyBroadcastRecord = ProxyBroadcastRecord.create(intent);
            Intent perIntent;
            if (proxyBroadcastRecord.mIntent != null) {
                proxyBroadcastRecord.mIntent.setExtrasClassLoader(BActivityThread.getApplication().getClassLoader());
                perIntent = proxyBroadcastRecord.mIntent;
            } else {
                perIntent = intent;
            }
            BRIIntentReceiver.get(mIntentReceiver).performReceive(perIntent, resultCode, data, extras, ordered, sticky, sendingUser);
        } catch (Throwable t) {
            Log.w("JomojHook", "performReceive failed: " + t);
            // The app never saw it, so it can't finish it: finish it here or the system kills us.
            finish(intent, resultCode, data, extras);
        }
    }

    /**
     * The token the system matches a finish against: since Android 14 the app's ApplicationThread
     * (the process), before that the receiver itself.
     */
    private IBinder finishToken() {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                Class<?> at = Class.forName("android.app.ActivityThread");
                Object thread = at.getMethod("currentActivityThread").invoke(null);
                Object appThread = at.getMethod("getApplicationThread").invoke(thread);
                return ((android.os.IInterface) appThread).asBinder();
            } catch (Throwable t) {
                Log.w("JomojHook", "no ApplicationThread: " + t);
            }
        }
        return asBinder();
    }

    private void finish(Intent intent, int resultCode, String data, Bundle extras) {
        try {
            Object am = ActivityManager.class.getMethod("getService").invoke(null);
            IBinder token = finishToken();
            for (Method m : am.getClass().getMethods()) {
                if (!m.getName().equals("finishReceiver")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 6) {
                    m.invoke(am, token, resultCode, data, extras, false, intent == null ? 0 : intent.getFlags());
                    return;
                }
                if (p.length == 5) {
                    m.invoke(am, token, resultCode, data, extras, false);
                    return;
                }
            }
        } catch (Throwable t) {
            Log.w("JomojHook", "finishReceiver failed: " + t);
        }
    }
}
