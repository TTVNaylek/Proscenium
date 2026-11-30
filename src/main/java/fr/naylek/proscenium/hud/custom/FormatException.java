package fr.naylek.proscenium.hud.custom;

/** Why a file was rejected: the field at fault and the reason, for the log. */
final class FormatException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    FormatException(String field, String reason) {
        super(field + ": " + reason);
    }
}
