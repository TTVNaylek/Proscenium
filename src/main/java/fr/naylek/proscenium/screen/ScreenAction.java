package fr.naylek.proscenium.screen;

/** What a button does. Registered with {@link ScreenActions#register}. */
@FunctionalInterface
public interface ScreenAction {
    /**
     * Runs when a button using this action is clicked, on the client thread. An exception is written to the log, skips the
     * next actions of the button and leaves the screen open.
     *
     * @param context arguments of the file, screen and current values
     */
    void run(ActionContext context);
}
