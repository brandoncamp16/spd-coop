package spdcoop.api.tutorial;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * One line in the game's log, once ever, the first time it is useful.
 *
 * @param id the id of the {@link Lesson} that teaches the same, if there is one: whoever has done that needs no tip
 */
public record Tip(String id, BooleanSupplier when, Supplier<String> text) {}
