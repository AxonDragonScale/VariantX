package com.example.variantxsample.multi.app;

import android.app.Activity;
import android.os.Bundle;
import com.example.variantxsample.core.CoreInfo;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(CoreInfo.LABEL + " app");
    }
}
