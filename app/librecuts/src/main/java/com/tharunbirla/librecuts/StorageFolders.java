package com.tharunbirla.librecuts;

import android.content.Context;
import android.content.Intent;
import android.content.UriPermission;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;

/** SAF destinations shared by the main app and the native editor. */
public final class StorageFolders {
    private StorageFolders() {}
    private static void validKind(String kind) {
        if (!"exports".equals(kind) && !"downloads".equals(kind) && !"projects".equals(kind))
            throw new IllegalArgumentException("Неизвестная папка");
    }
    public static String get(Context c,String kind) {
        validKind(kind);
        return c.getSharedPreferences("cf6_folders",0).getString(kind,"");
    }
    public static void set(Context c,String kind,Uri tree,int flags) throws IOException {
        validKind(kind);
        if(tree==null){c.getSharedPreferences("cf6_folders",0).edit().remove(kind).apply();return;}
        if(!"content".equals(tree.getScheme())||!DocumentsContract.isTreeUri(tree))throw new IOException("Выберите папку");
        int required=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        if((flags & required)!=required)throw new IOException("Нет разрешения на чтение и запись");
        c.getContentResolver().takePersistableUriPermission(tree,required);
        require(c,tree.toString());
        c.getSharedPreferences("cf6_folders",0).edit().putString(kind,tree.toString()).apply();
    }
    public static Uri require(Context c,String value) throws IOException {
        if(value==null||value.isEmpty())throw new IOException("Папка не выбрана");
        Uri tree=Uri.parse(value);
        if(!"content".equals(tree.getScheme())||!DocumentsContract.isTreeUri(tree))throw new IOException("Некорректная папка");
        for(UriPermission p:c.getContentResolver().getPersistedUriPermissions()){
            if(tree.equals(p.getUri())&&p.isReadPermission()&&p.isWritePermission())
                return DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
        }
        throw new IOException("Разрешение на папку потеряно. Выберите её снова.");
    }
    public static String label(Context c,String kind) {
        String value=get(c,kind);
        if(value.isEmpty())return "По умолчанию";
        try{
            Uri doc=require(c,value);
            try(android.database.Cursor cursor=c.getContentResolver().query(doc,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
                if(cursor!=null&&cursor.moveToFirst())return cursor.getString(0);
            }
            return DocumentsContract.getTreeDocumentId(Uri.parse(value));
        }catch(Exception e){return "Недоступна · выберите снова";}
    }
    public interface Check { void run() throws IOException; }
    // The provider handles duplicate filenames. Never open a previously existing file for writing.
    public static Uri write(Context c,String tree,String name,String mime,InputStream in,Check check) throws IOException {
        Uri parent=require(c,tree);
        Uri dst=null;
        try{
            String safe=name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").trim();
            if(safe.isEmpty())throw new IOException("Пустое имя файла");
            check.run();
            dst=DocumentsContract.createDocument(c.getContentResolver(),parent,mime,safe);
            if(dst==null)throw new IOException("Не удалось создать файл");
            try(OutputStream out=c.getContentResolver().openOutputStream(dst,"w")){
                if(out==null)throw new IOException("Не удалось открыть файл");
                byte[] buffer=new byte[65536];int n;long bytes=0;
                while((n=in.read(buffer))!=-1){check.run();out.write(buffer,0,n);bytes+=n;}
                check.run();if(bytes==0)throw new IOException("Пустой файл");
                out.flush();
            }
            check.run();return dst;
        }catch(Exception e){
            if(dst!=null)try{DocumentsContract.deleteDocument(c.getContentResolver(),dst);}catch(Exception ignored){}
            if(e instanceof IOException)throw (IOException)e;
            throw new IOException("Не удалось записать в выбранную папку: "+e.getMessage(),e);
        }
    }
    public static Uri copy(Context c,String tree,String name,String mime,File file,Check check) throws IOException {
        try(InputStream in=new FileInputStream(file)){return write(c,tree,name,mime,in,check);}
    }
}
