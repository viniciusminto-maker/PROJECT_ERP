# Regras do R8 para o release (minifyEnabled true, revisão de 04/11/2026).
# O Capacitor acha os plugins pelo nome (anotação @CapacitorPlugin) e chama os métodos @PluginMethod por reflexão:
# esses nomes não podem ser trocados nem removidos.
-keep @com.getcapacitor.annotation.CapacitorPlugin public class * {
    @com.getcapacitor.PluginMethod public <methods>;
    public <init>(...);
}
-keep class com.getcapacitor.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# plugins próprios do app (HoraAutomatica, Cofre) e a activity
-keep class com.projecterp.pontoweb.** { *; }

# pontes JavaScript do WebView
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# linhas nos erros do Android Vitals sem expor o nome dos arquivos
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
