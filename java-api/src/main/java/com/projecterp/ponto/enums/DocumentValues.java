package com.projecterp.ponto.enums;

/*
 * The values the documents module stores (doc_documentos_api / doc_assinaturas_api, still in Portuguese until the
 * database rename is turned on, docs/contrato/banco.md) and their names in the API contract (English).
 */
public final class DocumentValues {
    private DocumentValues() {}

    /** a copy of a document: ds_status */
    public enum Status implements StoredValue {
        SIGNED("assinado", "signed"),
        PENDING("pendente", "pending");

        private final String stored;
        private final String api;

        Status(String stored, String api) {
            this.stored = stored;
            this.api = api;
        }

        @Override
        public String stored() {
            return stored;
        }

        @Override
        public String api() {
            return api;
        }

        /** anything not signed is pending (as the queries always did: ds_status <> 'assinado') */
        public static String apiOf(String stored) {
            return SIGNED.stored.equals(stored) ? SIGNED.api : PENDING.api;
        }
    }

    /** where a document came from: ds_origem */
    public enum Source implements StoredValue {
        MANUAL("manual", "manual"),
        CLOSURE("fechamento", "closure");

        private final String stored;
        private final String api;

        Source(String stored, String api) {
            this.stored = stored;
            this.api = api;
        }

        @Override
        public String stored() {
            return stored;
        }

        @Override
        public String api() {
            return api;
        }

        /** the API value of a stored value (the stored value itself when unknown) */
        public static String apiOf(String stored) {
            Source s = StoredValue.ofStored(Source.class, stored);
            return s == null ? stored : s.api;
        }

        /** the stored value of an API value; null when unknown */
        public static String storedOf(String api) {
            Source s = StoredValue.ofApi(Source.class, api);
            return s == null ? null : s.stored;
        }
    }

    /** where the signature goes in an HTML document: ds_pos_html */
    public enum HtmlPosition implements StoredValue {
        MARKER("marcador", "marker"),
        END("fim", "end");

        private final String stored;
        private final String api;

        HtmlPosition(String stored, String api) {
            this.stored = stored;
            this.api = api;
        }

        @Override
        public String stored() {
            return stored;
        }

        @Override
        public String api() {
            return api;
        }

        /** null stays null; anything not the marker is the end */
        public static String apiOf(String stored) {
            if (stored == null) return null;
            return MARKER.stored.equals(stored) ? MARKER.api : END.api;
        }
    }

    /** the stored file type: ds_tipo (already English: pdf | html) */
    public static final String TYPE_PDF = "pdf";

    public static final String TYPE_HTML = "html";
}
