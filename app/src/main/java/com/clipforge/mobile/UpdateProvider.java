package com.clipforge.mobile;
import android.content.*;import android.database.*;import android.net.Uri;import android.os.*;import android.provider.OpenableColumns;import java.io.*;
public class UpdateProvider extends ContentProvider {
 public boolean onCreate(){return true;}
 private File file(Uri u){if(!"/update.apk".equals(u.getPath()))throw new IllegalArgumentException();return new File(getContext().getCacheDir(),"update.apk");}
 public String getType(Uri u){return "application/vnd.android.package-archive";}
 public ParcelFileDescriptor openFile(Uri u,String m)throws FileNotFoundException{if(!"r".equals(m))throw new SecurityException();return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);}
 public Cursor query(Uri u,String[] p,String s,String[] a,String o){File f=file(u);String[] cols=p==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:p;MatrixCursor c=new MatrixCursor(cols);Object[] r=new Object[cols.length];for(int i=0;i<cols.length;i++)r[i]=OpenableColumns.DISPLAY_NAME.equals(cols[i])?"ClipForge.apk":OpenableColumns.SIZE.equals(cols[i])?f.length():null;c.addRow(r);return c;}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
