package dev.umesh.wheelcam;

import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.car.app.CarAppService;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;

public final class WheelCamService extends CarAppService {

    static final String TAG = "WheelCam";

    @NonNull
    @Override
    public HostValidator createHostValidator() {
        // ponytail: allow-all hosts is fine for a personal debug build; use an allowlist before any Play release
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;
    }

    @NonNull
    @Override
    public Session onCreateSession() {
        Log.i(TAG, "car host connected, session created");
        return new Session() {
            @NonNull
            @Override
            public Screen onCreateScreen(@NonNull Intent intent) {
                Log.i(TAG, "creating camera screen");
                return new WheelCamScreen(getCarContext());
            }
        };
    }
}
