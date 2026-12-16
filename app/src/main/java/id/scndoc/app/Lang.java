package id.scndoc.app;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.Locale;

public final class Lang extends Application {
    private static volatile Resources localized;

    @Override public void onCreate(){
        super.onCreate();
        configure(this, getSharedPreferences("display", MODE_PRIVATE).getBoolean("english", false));
    }

    static void select(Context context, boolean english){
        context.getSharedPreferences("display", MODE_PRIVATE).edit().putBoolean("english", english).apply();
        configure(context.getApplicationContext(), english);
    }

    private static void configure(Context context, boolean english){
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(english ? Locale.ENGLISH : Locale.forLanguageTag("id-ID"));
        localized = context.createConfigurationContext(config).getResources();
    }

    static Locale locale(){ return localized.getConfiguration().getLocales().get(0); }
    static boolean english(){ return "en".equals(locale().getLanguage()); }
    static String text(int id){ return localized.getString(id); }
}
