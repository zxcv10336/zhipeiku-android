package io.github.zxcv10336.zhipeiku;

import android.app.Application;
import android.content.Context;

public class App extends Application {
    private static App instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // 提前初始化法规库与规则引擎（后台加载）
        LawLibraryPreload.touch(this);
    }

    public static Context ctx() {
        return instance;
    }

    private static final class LawLibraryPreload {
        static void touch(Context c) {
            io.github.zxcv10336.zhipeiku.data.LawLibrary.get(c);
            io.github.zxcv10336.zhipeiku.data.ScenarioEngine.get(c);
        }
    }
}
