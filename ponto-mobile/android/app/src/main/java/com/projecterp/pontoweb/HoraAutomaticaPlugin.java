package com.projecterp.pontoweb;

import android.content.Intent;
import android.provider.Settings;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Confere se o celular usa "Data e hora automáticas" (hora da rede) e abre a tela de ajuste de data/hora.
 * O app só deixa bater o ponto com a data e a hora da rede ligadas.
 */
@CapacitorPlugin(name = "HoraAutomatica")
public class HoraAutomaticaPlugin extends Plugin {

    @PluginMethod
    public void verificar(PluginCall call) {
        JSObject r = new JSObject();
        r.put("hora", lerGlobal(Settings.Global.AUTO_TIME));
        r.put("fuso", lerGlobal(Settings.Global.AUTO_TIME_ZONE));
        call.resolve(r);
    }

    @PluginMethod
    public void abrirAjustes(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_DATE_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            call.reject("Não foi possível abrir os ajustes de data e hora: " + e.getMessage());
        }
    }

    private boolean lerGlobal(String chave) {
        try {
            return Settings.Global.getInt(getContext().getContentResolver(), chave) == 1;
        } catch (Settings.SettingNotFoundException e) {
            return false;
        }
    }
}
