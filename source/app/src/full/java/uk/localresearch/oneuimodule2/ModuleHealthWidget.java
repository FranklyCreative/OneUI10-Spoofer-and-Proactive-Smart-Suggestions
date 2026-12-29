package uk.localresearch.oneuimodule2;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Read-only widget. Reads the current process's hook signal, never probes other processes. */
public final class ModuleHealthWidget extends AppWidgetProvider {
    static String status(boolean enabled, boolean loaded) {
        return !enabled ? "Module switched off" : loaded ? "Hook loaded in app" : "Hook not detected";
    }

    static void refresh(Context context) {
        AppWidgetManager manager=AppWidgetManager.getInstance(context);
        if (manager==null) return;
        int[] ids=manager.getAppWidgetIds(new ComponentName(context,ModuleHealthWidget.class));
        if (ids!=null && ids.length>0) new ModuleHealthWidget().onUpdate(context,manager,ids);
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        boolean enabled=context.getSharedPreferences(Config.PREFS,Context.MODE_PRIVATE)
                .getBoolean(Config.K_ENABLED,Config.D_ENABLED);
        RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.module_health_widget);
        views.setTextViewText(R.id.module_widget_edition,Config.IS_PREVIEW?"OneUi Pro Preview":"OneUi Pro Full");
        views.setTextViewText(R.id.module_widget_status,status(enabled,SettingsActivity.isModuleActive()));
        Intent intent=new Intent(context,SettingsActivity.class)
                .setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        views.setOnClickPendingIntent(R.id.module_card, PendingIntent.getActivity(context,0,intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        manager.updateAppWidget(ids,views);
    }
}
