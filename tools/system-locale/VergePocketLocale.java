import android.content.res.Configuration;
import android.os.LocaleList;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.reflect.Method;

/**
 * Tiny app_process entry point used by SystemLocaleSync through the embedded
 * privileged shell (UID 2000) on Android 13+. It mirrors LocaleManager's
 * system-locale API: read the current Configuration, replace its LocaleList
 * and persist it through IActivityManager.updatePersistentConfiguration.
 *
 * The result (before= / after= / error=) is written to a shell-readable file
 * instead of relying on app_process stdout/stderr forwarding.
 */
public class VergePocketLocale {
    private static final String OUT = "/data/local/tmp/vergepocket-locale.out";

    public static void main(String[] args) {
        PrintWriter out = null;
        try {
            out = new PrintWriter(new FileWriter(OUT), true);
            if (args.length < 1 || args[0].trim().isEmpty()) {
                out.println("error=missing locale tags");
                return;
            }
            LocaleList requested = LocaleList.forLanguageTags(args[0].trim());
            Class<?> amClass = Class.forName("android.app.ActivityManager");
            Object am = amClass.getMethod("getService").invoke(null);
            Object conf = am.getClass().getMethod("getConfiguration").invoke(am);
            String before = ((Configuration) conf).getLocales().toLanguageTags();
            Method setLocales = Configuration.class.getMethod("setLocales", LocaleList.class);
            setLocales.invoke(conf, requested);
            Method update = am.getClass().getMethod("updatePersistentConfiguration", Configuration.class);
            update.invoke(am, conf);
            Object newConf = am.getClass().getMethod("getConfiguration").invoke(am);
            String after = ((Configuration) newConf).getLocales().toLanguageTags();
            out.println("before=" + before);
            out.println("after=" + after);
        } catch (Throwable t) {
            if (out != null) {
                out.println("error=" + t);
                Throwable cause = t.getCause();
                while (cause != null) {
                    out.println("cause=" + cause);
                    cause = cause.getCause();
                }
            }
        } finally {
            if (out != null) out.close();
        }
    }
}
