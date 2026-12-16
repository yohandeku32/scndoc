package id.scndoc.app;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.fragment.app.FragmentActivity;

public final class UnlockActivity extends FragmentActivity {
    static final int CHECK=861, ENABLE=862;
    static final int METHODS=BiometricManager.Authenticators.BIOMETRIC_WEAK
            |BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    private static int visible;
    private static boolean unlocked;
    private BiometricPrompt prompt;
    private TextView status;

    static boolean enabled(Activity a){
        return a.getSharedPreferences("privacy",MODE_PRIVATE).getBoolean("lock",false);
    }
    static void set(Activity a,boolean enabled){
        a.getSharedPreferences("privacy",MODE_PRIVATE).edit().putBoolean("lock",enabled).apply();
        unlocked=enabled;
        if(enabled)a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    static boolean enter(Activity a,boolean waiting){
        visible++;
        if(!enabled(a))return false;
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(waiting)return true;
        if(unlocked)return false;
        a.getWindow().getDecorView().setVisibility(View.INVISIBLE);
        a.startActivityForResult(new Intent(a,UnlockActivity.class),CHECK);
        a.overridePendingTransition(0,0);
        return true;
    }
    static void leave(Activity a){
        visible=Math.max(0,visible-1);
        if(visible==0&&!a.isChangingConfigurations())unlocked=false;
    }
    static boolean handle(Activity a,int code,int result){
        if(code!=CHECK&&code!=ENABLE)return false;
        if(result==RESULT_OK){
            if(code==ENABLE)set(a,true);
            unlocked=true;
            a.getWindow().getDecorView().setVisibility(View.VISIBLE);
        }else if(code==CHECK)a.finishAffinity();
        return true;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(0xff111418);
        TextView title=new TextView(this);title.setText(R.string.scndoc_name);title.setTextSize(32);
        title.setTextColor(0xffffffff);box.addView(title);
        status=new TextView(this);status.setGravity(Gravity.CENTER);
        status.setText(Lang.text(R.string.ui_confirm_your_identity));status.setPadding(42,32,42,42);box.addView(status);
        Button retry=new Button(this);retry.setText(Lang.text(R.string.ui_continue));retry.setAllCaps(false);
        retry.setOnClickListener(v->authenticate());box.addView(retry);
        Button exit=new Button(this);exit.setText(Lang.text(R.string.ui_cancel));exit.setAllCaps(false);
        exit.setOnClickListener(v->finish());box.addView(exit);
        setContentView(box);
        prompt=new BiometricPrompt(this,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                unlocked=true;setResult(RESULT_OK);finish();
            }
            @Override public void onAuthenticationError(int code,CharSequence message){
                status.setText(message);
            }
        });
        if(state==null)authenticate();
    }
    void authenticate(){
        prompt.authenticate(new BiometricPrompt.PromptInfo.Builder()
            .setTitle(Lang.text(R.string.ui_unlock_scndoc)).setAllowedAuthenticators(METHODS).build());
    }
}
