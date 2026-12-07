package com.projecterp.pontoweb;

import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        // plugin próprio: confere "Data e hora automáticas" do celular (o ponto só vale com a hora da rede)
        registerPlugin(HoraAutomaticaPlugin.class);
        // plugin próprio: chave da cifra local (Android Keystore) para o que o app guarda no aparelho
        registerPlugin(CofrePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
