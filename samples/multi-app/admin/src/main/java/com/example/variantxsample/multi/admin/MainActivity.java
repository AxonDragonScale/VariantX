package com.example.variantxsample.multi.admin;

import android.app.Activity;
import android.os.Bundle;
import com.example.variantxsample.core.CoreInfo;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(CoreInfo.LABEL + " admin");
    }
}
