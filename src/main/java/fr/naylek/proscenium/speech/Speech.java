package fr.naylek.proscenium.speech;

import java.util.ArrayList;
import java.util.List;

/** What one character is saying: pages, letters appearing one by one, and when it is over. Without any drawing. */
final class Speech {
    /** Ticks each letter adds to the time a finished page stays. */
    private static final float HOLD_PER_LETTER = 1.2F;

    private final float speed;
    private final int hold;
    private final int perPage;
    private final int departure;
    private List<List<String>> pages = List.of(List.of(""));
    private int page;
    /** Ticks since the page began. */
    private int pageAge;
    private boolean revealed;
    /** Ticks since the page is complete. */
    private int held;
    private int age;
    /** Ticks since the departure, -1 before it. */
    private int left = -1;

    /**
     * @param speed     letters per tick, 0 for all at once
     * @param hold      ticks a finished page stays, besides its letters
     * @param perPage   lines of a page
     * @param departure ticks the bubble takes to leave
     */
    Speech(float speed, int hold, int perPage, int departure) {
        this.speed = speed;
        this.hold = hold;
        this.perPage = perPage;
        this.departure = departure;
    }

    /** Starts a new text, already cut into lines. The bubble itself does not start again. */
    void say(List<String> lines) {
        List<List<String>> cut = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += perPage) {
            cut.add(List.copyOf(lines.subList(i, Math.min(lines.size(), i + perPage))));
        }
        pages = cut.isEmpty() ? List.of(List.of("")) : List.copyOf(cut);
        turn(0);
    }

    private void turn(int to) {
        page = to;
        pageAge = 0;
        held = 0;
        revealed = speed <= 0F || letters() == 0;
    }

    private int letters() {
        return pages.get(page).stream().mapToInt(line -> line.codePointCount(0, line.length())).sum();
    }

    /** Lets a tick pass; false once the bubble is gone. */
    boolean tick() {
        age++;
        if (left >= 0) {
            return ++left < departure;
        }
        pageAge++;
        if (!revealed) {
            revealed = pageAge * speed >= letters();
        } else if (++held >= hold + (int) (letters() * HOLD_PER_LETTER) && !next()) {
            close();
        }
        return true;
    }

    private boolean next() {
        if (page + 1 >= pages.size()) {
            return false;
        }
        turn(page + 1);
        return true;
    }

    /** Completes the page, then turns it; false when there is nothing left to show. */
    boolean advance() {
        if (left >= 0) {
            return false;
        }
        if (!revealed) {
            revealed = true;
            return true;
        }
        return next();
    }

    void close() {
        if (left < 0) {
            left = 0;
        }
    }

    boolean leaving() {
        return left >= 0;
    }

    /** The lines of the page, as far as they are written. */
    List<String> shown(float partialTick) {
        List<String> lines = pages.get(page);
        if (revealed) {
            return lines;
        }
        int room = (int) ((pageAge + partialTick) * speed);
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            if (room <= 0) {
                break;
            }
            int length = line.codePointCount(0, line.length());
            out.add(length <= room ? line : line.substring(0, line.offsetByCodePoints(0, room)));
            room -= length;
        }
        return out;
    }

    List<List<String>> pages() {
        return pages;
    }

    /** From 1. */
    int page() {
        return page + 1;
    }

    /** Whether the page is complete. */
    boolean done() {
        return revealed;
    }

    float age(float partialTick) {
        return age + partialTick;
    }

    /** Ticks since the departure, negative before it. */
    float left(float partialTick) {
        return left < 0 ? -1F : left + partialTick;
    }
}
