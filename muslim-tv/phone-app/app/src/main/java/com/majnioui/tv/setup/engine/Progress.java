package com.majnioui.tv.setup.engine;

/** What the setup tells the screen as it goes. */
public interface Progress {
    /** A new step: number (1-based) of total, and its title. */
    void step(int number, int total, String title);

    /** One line of detail, for the "Show details" list. */
    void line(String text);
}
