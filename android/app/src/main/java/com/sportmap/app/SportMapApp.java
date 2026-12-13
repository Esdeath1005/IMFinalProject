package com.sportmap.app;

import android.app.Application;

import com.sportmap.app.common.network.Session;

/**
 * App 啟動時最先執行：讀出手機裡存的登入狀態。
 * Runs first when the app starts: loads the saved sign-in state.
 */
public class SportMapApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Session.init(this);
    }
}
