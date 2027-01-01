package home.phoneremote;

import android.app.Application;
import android.content.Intent;

public final class App extends Application {
    static App self;
    Pairing pairing;

    @Override public void onCreate() {
        super.onCreate();
        self = this;
        pairing = new Pairing(new PrefsStore(this));
    }

    void startRemote() {
        startForegroundService(new Intent(this, RemoteService.class));
    }
}
