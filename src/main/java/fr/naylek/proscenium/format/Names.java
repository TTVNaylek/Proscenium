package fr.naylek.proscenium.format;

import java.util.function.Predicate;

/** The variables a file may use, and which of them hold an item. */
@FunctionalInterface
public interface Names extends Predicate<String> {
    default boolean item(String name) {
        return false;
    }

    static Names of(Predicate<String> all, Predicate<String> items) {
        return new Names() {
            @Override
            public boolean test(String name) {
                return all.test(name);
            }

            @Override
            public boolean item(String name) {
                return items.test(name);
            }
        };
    }
}
