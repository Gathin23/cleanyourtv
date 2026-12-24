package local.catchuptiles;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * One tile per service: each activity starts the firmware YouView intent that Sony
 * Select's tiles build (decoded from its bytecode and verified on the TV with
 * `am start`), then finishes so the broadcaster's HbbTV app is what the user sees.
 * CP_SELECTED codes validated on the BRAVIA: bbc, itv, channel4, channel5.
 * Subclasses (BbcIPlayer, ItvX, Channel4, Channel5) live in their own files:
 * Android instantiates activity classes via reflection, so they must be public.
 */
public class Trampoline extends Activity {

    private static final String ACTION = "com.sony.dtv.youview.startYouViewActivityFromHome";
    private static final String PKG = "com.sony.dtv.youview";
    private static final String CLS = "com.sony.dtv.youview.YouViewMainActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent i = new Intent(ACTION);
        i.setClassName(PKG, CLS);
        i.putExtra("CP_SELECTED", cp());
        startActivity(i);
        finish();
    }

    protected String cp() {
        return "";
    }
}
