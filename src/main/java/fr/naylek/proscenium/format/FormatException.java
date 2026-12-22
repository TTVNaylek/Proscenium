package fr.naylek.proscenium.format;

/** Why a file was rejected: the field at fault and the reason, for the log. */
public final class FormatException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public FormatException(String field, String reason) {
        super(field + ": " + reason);
    }
}
