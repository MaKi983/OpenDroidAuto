package it.smg.hu.ui.notification;

import android.content.Context;
import android.content.Intent;
import android.view.Gravity;

import it.smg.hu.R;
import it.smg.hu.manager.ConnectionManager;
import it.smg.hu.service.ODAService;
import it.smg.hu.ui.PlayerActivity;

public class StartNotification extends Notification {

    private static final String TAG = "StartNotification";

    private static StartNotification instance_;

    public static StartNotification instance(Context ctx){
        if (instance_ == null){
            instance_ = new StartNotification(ctx);
        }

        return instance_;
    }

    public static void dismissIfShown() {
        if (instance_ != null) instance_.dismiss();
    }

    @Override
    protected boolean canShow() {
        ConnectionManager connection = ConnectionManager.instance();
        return connection.canOfferStart(ODAService.MODE_USB, PlayerActivity.isActive());
    }

    private StartNotification(Context ctx){
        super(ctx);

        setDismissible(false);
        setPosition(Gravity.TOP);

        layoutResId_ = R.layout.usb_start_notification;
        viewResId_ = R.id.usb_start_content;

        setOnClickListener(view -> {
            Intent i = new Intent(ctx_.getApplicationContext(), PlayerActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            i.putExtra("mode", ODAService.MODE_USB);
//            i.putExtra("mode", ODAService.MODE_WIFI);
            ctx_.getApplicationContext().startActivity(i);
            dialog_.dismiss();
        });
    }

    @Override
    protected void createUi(INotificationEvent event) {}

    @Override
    protected String tag() {
        return TAG;
    }
}
