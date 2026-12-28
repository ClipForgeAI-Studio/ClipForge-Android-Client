package com.clipforge.mobile;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import com.tharunbirla.librecuts.ClientLicense;
/** OWNER opens the separate password-protected admin site through its configured HTTPS endpoint. */
final class AdminLink {
    static void show(MainActivity a){
        if(ClientLicense.isClient(a))return;
        EditText url=new EditText(a);url.setSingleLine();url.setText(a.prefs.getString("admin_https",""));url.setHint("https://имя.tailnet.ts.net");
        new AlertDialog.Builder(a).setTitle("ClipForge Admin").setMessage("Запустите Admin на ПК. Для телефона нужен настроенный владельцем защищённый HTTPS-адрес в вашей Tailscale-сети. Вход отдельным паролем.")
          .setView(url).setNegativeButton("Отмена",null).setPositiveButton("Открыть",(d,w)->{
             String value=url.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
             if(!value.matches("https://[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.ts\\.net/?")){a.toast("Укажите точный HTTPS-адрес .ts.net");return;}
             a.prefs.edit().putString("admin_https",value).apply();try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(value)));}catch(Exception e){a.toast(e.getMessage());}
          }).show();
    }
}
