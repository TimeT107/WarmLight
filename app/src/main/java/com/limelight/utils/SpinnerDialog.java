package com.limelight.utils;

import java.util.ArrayList;
import java.util.Iterator;

import android.app.Activity;

import com.limelight.ui.dialog.LoadingDialogHost;

/**
 * 连接中/加载中弹层。界面由 Compose 的 LoadingDialogHost 以 MD3E 样式绘制，
 * 不再使用系统 ProgressDialog。
 */
public class SpinnerDialog implements Runnable {
    private final String title;
    private final String message;
    private final Activity activity;
    private LoadingDialogHost host;
    private final boolean finish;

    private static final ArrayList<SpinnerDialog> rundownDialogs = new ArrayList<>();

    private SpinnerDialog(Activity activity, String title, String message, boolean finish)
    {
        this.activity = activity;
        this.title = title;
        this.message = message;
        this.host = null;
        this.finish = finish;
    }

    public static SpinnerDialog displayDialog(Activity activity, String title, String message, boolean finish)
    {
        SpinnerDialog spinner = new SpinnerDialog(activity, title, message, finish);
        activity.runOnUiThread(spinner);
        return spinner;
    }

    public static void closeDialogs(Activity activity)
    {
        synchronized (rundownDialogs) {
            Iterator<SpinnerDialog> i = rundownDialogs.iterator();
            while (i.hasNext()) {
                SpinnerDialog dialog = i.next();
                if (dialog.activity == activity) {
                    i.remove();
                    if (dialog.host != null && dialog.host.isShowing()) {
                        dialog.host.dismiss();
                    }
                    dialog.host = null;
                }
            }
        }
    }

    public void dismiss()
    {
        // Running again with host != null will destroy it
        activity.runOnUiThread(this);
    }

    public void setMessage(final String message)
    {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (host != null) {
                    host.updateMessage(message);
                }
            }
        });
    }

    @Override
    public void run() {

        // If we're dying, don't bother doing anything
        if (activity.isFinishing()) {
            return;
        }

        if (host == null)
        {
            host = new LoadingDialogHost(activity);
            host.show(title, message, finish, new Runnable() {
                @Override
                public void run() {
                    synchronized (rundownDialogs) {
                        rundownDialogs.remove(SpinnerDialog.this);
                    }
                    activity.finish();
                }
            });

            synchronized (rundownDialogs) {
                rundownDialogs.add(this);
            }
        }
        else
        {
            synchronized (rundownDialogs) {
                rundownDialogs.remove(this);
            }
            host.dismiss();
            host = null;
        }
    }
}
