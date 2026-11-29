package com.fujizeno.zenocode;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(ZenoVpnPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
