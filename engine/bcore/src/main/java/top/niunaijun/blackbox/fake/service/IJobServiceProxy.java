package top.niunaijun.blackbox.fake.service;

import android.app.job.JobInfo;
import android.content.Context;
import android.os.IBinder;

import java.lang.reflect.Method;

import black.android.app.job.BRIJobSchedulerStub;
import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;

/**
 * Created by Milk on 4/2/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class IJobServiceProxy extends BinderInvocationStub {
    public static final String TAG = "JobServiceStub";

    public IJobServiceProxy() {
        super(BRServiceManager.get().getService(Context.JOB_SCHEDULER_SERVICE));
    }

    @Override
    protected Object getWho() {
        IBinder jobScheduler = BRServiceManager.get().getService("jobscheduler");
        return BRIJobSchedulerStub.get().asInterface(jobScheduler);
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(Context.JOB_SCHEDULER_SERVICE);
    }

    @ProxyMethod("schedule")
    public static class Schedule extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            // Jomoj: Android 14+ prepends a (usually null) namespace argument, so
            // locate the JobInfo by type instead of assuming args[0].
            int index = indexOfJobInfo(args);
            if (index < 0) {
                return method.invoke(who, args);
            }
            JobInfo proxyJobInfo = BlackBoxCore.getBJobManager()
                    .schedule((JobInfo) args[index]);
            args[index] = proxyJobInfo;
            return method.invoke(who, args);
        }
    }

    @ProxyMethod("cancel")
    public static class Cancel extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            // Jomoj: Android 14+ uses cancel(String namespace, int jobId).
            int index = lastIndexOfInteger(args);
            if (index < 0) {
                return method.invoke(who, args);
            }
            args[index] = BlackBoxCore.getBJobManager()
                    .cancel(BActivityThread.getAppConfig().processName, (Integer) args[index]);
            return method.invoke(who, args);
        }
    }

    @ProxyMethod("cancelAll")
    public static class CancelAll extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            BlackBoxCore.getBJobManager().cancelAll(BActivityThread.getAppConfig().processName);
            return method.invoke(who, args);
        }
    }


    @ProxyMethod("enqueue")
    public static class Enqueue extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            // Jomoj: Android 14+ prepends a (usually null) namespace argument, so
            // locate the JobInfo by type instead of assuming args[0].
            int index = indexOfJobInfo(args);
            if (index < 0) {
                return method.invoke(who, args);
            }
            JobInfo proxyJobInfo = BlackBoxCore.getBJobManager()
                    .schedule((JobInfo) args[index]);
            args[index] = proxyJobInfo;
            return method.invoke(who, args);
        }
    }

    private static int indexOfJobInfo(Object[] args) {
        if (args == null) return -1;
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof JobInfo) return i;
        }
        return -1;
    }

    private static int lastIndexOfInteger(Object[] args) {
        if (args == null) return -1;
        for (int i = args.length - 1; i >= 0; i--) {
            if (args[i] instanceof Integer) return i;
        }
        return -1;
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }
}
