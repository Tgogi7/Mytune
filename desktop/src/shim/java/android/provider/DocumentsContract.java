package android.provider;

import android.net.Uri;

/**
 * Desktop stand-in for Android's DocumentsContract, as the shared sticker code walks a
 * picked folder tree with it. The desktop's own file picker walks folders itself, so
 * nothing ever calls these here.
 */
public final class DocumentsContract {

    private DocumentsContract() {}

    public static String getTreeDocumentId(Uri treeUri) {
        throw new UnsupportedOperationException("The desktop picks folders its own way");
    }

    public static Uri buildChildDocumentsUriUsingTree(Uri treeUri, String documentId) {
        throw new UnsupportedOperationException("The desktop picks folders its own way");
    }

    public static Uri buildDocumentUriUsingTree(Uri treeUri, String documentId) {
        throw new UnsupportedOperationException("The desktop picks folders its own way");
    }

    public static final class Document {
        private Document() {}

        public static final String COLUMN_DOCUMENT_ID = "document_id";
        public static final String COLUMN_MIME_TYPE = "mime_type";
        public static final String MIME_TYPE_DIR = "vnd.android.document/dir";
    }
}
