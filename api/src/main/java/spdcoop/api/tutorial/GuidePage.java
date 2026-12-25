package spdcoop.api.tutorial;

import java.util.function.Supplier;

/** A page of the guidebook. {@code picture} is one of the game's item pictures. The text is asked for each time, as buttons may have changed. */
public record GuidePage(String title, int picture, Supplier<String> text) {}
