package fr.naylek.proscenium.moment;

/** What changes on a boss bar from one tick to the next. Without any drawing. */
final class BarState {
    /** Ticks the lost health stays visible before it catches up. */
    private static final int WAIT = 8;
    private static final float CATCH_UP = 0.15F;
    /** Length of a hit, in ticks. */
    private static final float HIT = 10F;
    private static final float SMALLEST = 0.0005F;

    private float progress;
    private float trail;
    private float trailBefore;
    private int age;
    private int sinceHit = 1000;
    /** Ticks since the bar went away, negative while it is there. */
    private int left = -1;

    BarState(float progress) {
        this.progress = progress;
        trail = progress;
        trailBefore = progress;
    }

    /** What the editor shows. */
    static BarState sample() {
        BarState state = new BarState(0.6F);
        state.trail = 0.7F;
        state.trailBefore = 0.7F;
        state.age = 100000;
        return state;
    }

    void tick(float now) {
        age++;
        sinceHit++;
        if (left >= 0) {
            left++;
        }
        if (now < progress - SMALLEST) {
            sinceHit = 0;
        }
        progress = now;
        trailBefore = trail;
        if (progress >= trail) {
            trail = progress;
        } else if (sinceHit > WAIT) {
            trail += (progress - trail) * CATCH_UP;
            if (trail - progress < 0.002F) {
                trail = progress;
            }
        }
    }

    void leave() {
        if (left < 0) {
            left = 0;
        }
    }

    boolean leaving() {
        return left >= 0;
    }

    boolean gone(int departure) {
        return left >= departure;
    }

    float age(float partialTick) {
        return age + partialTick;
    }

    float left(float partialTick) {
        return left < 0 ? -1F : left + partialTick;
    }

    float progress() {
        return progress;
    }

    /** Rounded up, so that a boss still alive never reads 0; the margin is for what a fraction loses on its way. */
    int percent() {
        return progress <= 0F ? 0 : Math.max(1, (int) Math.ceil(progress * 100.0 - 0.01));
    }

    float trail(float partialTick) {
        return trailBefore + (trail - trailBefore) * partialTick;
    }

    /** 1 on a hit, 0 half a second later. */
    float hit(float partialTick) {
        return Math.max(0F, 1F - (sinceHit + partialTick) / HIT);
    }
}
