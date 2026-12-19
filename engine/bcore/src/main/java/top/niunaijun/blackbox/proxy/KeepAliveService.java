package top.niunaijun.blackbox.proxy;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;

/**
 * Jomoj: an empty service in each clone process (":pN"). The engine process, which runs as a
 * foreground service, stays bound to it while the clone process lives. Android then ranks the
 * clone process like the engine instead of as an idle cached process, so it is not frozen or
 * killed during long screen-off / Doze periods and the app keeps its connection (messages and
 * notifications keep arriving).
 */
public class KeepAliveService extends Service {
    private final IBinder mBinder = new Binder();

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_NOT_STICKY;
    }

    public static class P0 extends KeepAliveService {
    }

    public static class P1 extends KeepAliveService {
    }

    public static class P2 extends KeepAliveService {
    }

    public static class P3 extends KeepAliveService {
    }

    public static class P4 extends KeepAliveService {
    }

    public static class P5 extends KeepAliveService {
    }

    public static class P6 extends KeepAliveService {
    }

    public static class P7 extends KeepAliveService {
    }

    public static class P8 extends KeepAliveService {
    }

    public static class P9 extends KeepAliveService {
    }

    public static class P10 extends KeepAliveService {
    }

    public static class P11 extends KeepAliveService {
    }

    public static class P12 extends KeepAliveService {
    }

    public static class P13 extends KeepAliveService {
    }

    public static class P14 extends KeepAliveService {
    }

    public static class P15 extends KeepAliveService {
    }

    public static class P16 extends KeepAliveService {
    }

    public static class P17 extends KeepAliveService {
    }

    public static class P18 extends KeepAliveService {
    }

    public static class P19 extends KeepAliveService {
    }

    public static class P20 extends KeepAliveService {
    }

    public static class P21 extends KeepAliveService {
    }

    public static class P22 extends KeepAliveService {
    }

    public static class P23 extends KeepAliveService {
    }

    public static class P24 extends KeepAliveService {
    }

    public static class P25 extends KeepAliveService {
    }

    public static class P26 extends KeepAliveService {
    }

    public static class P27 extends KeepAliveService {
    }

    public static class P28 extends KeepAliveService {
    }

    public static class P29 extends KeepAliveService {
    }

    public static class P30 extends KeepAliveService {
    }

    public static class P31 extends KeepAliveService {
    }

    public static class P32 extends KeepAliveService {
    }

    public static class P33 extends KeepAliveService {
    }

    public static class P34 extends KeepAliveService {
    }

    public static class P35 extends KeepAliveService {
    }

    public static class P36 extends KeepAliveService {
    }

    public static class P37 extends KeepAliveService {
    }

    public static class P38 extends KeepAliveService {
    }

    public static class P39 extends KeepAliveService {
    }

    public static class P40 extends KeepAliveService {
    }

    public static class P41 extends KeepAliveService {
    }

    public static class P42 extends KeepAliveService {
    }

    public static class P43 extends KeepAliveService {
    }

    public static class P44 extends KeepAliveService {
    }

    public static class P45 extends KeepAliveService {
    }

    public static class P46 extends KeepAliveService {
    }

    public static class P47 extends KeepAliveService {
    }

    public static class P48 extends KeepAliveService {
    }

    public static class P49 extends KeepAliveService {
    }
}
