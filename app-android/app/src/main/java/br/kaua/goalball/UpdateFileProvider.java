package br.kaua.goalball;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Entrega só o APK de atualização já baixado e conferido pelo jogo
 * (cache/atualizacoes/jogo-de-goalball.apk) para o instalador do Android,
 * sem precisar baixar arquivo manualmente nem usar a pasta Downloads.
 */
public class UpdateFileProvider extends ContentProvider {
    private File updateFile() {
        return new File(new File(getContext().getCacheDir(), "atualizacoes"), "jogo-de-goalball.apk");
    }

    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = updateFile();
        if (!f.exists()) throw new FileNotFoundException("atualização não baixada");
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        File f = updateFile();
        MatrixCursor cursor = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        cursor.addRow(new Object[]{"jogo-de-goalball.apk", f.exists() ? f.length() : 0L});
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
