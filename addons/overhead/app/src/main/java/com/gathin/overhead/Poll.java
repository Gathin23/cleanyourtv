package com.gathin.overhead;

import java.util.List;

/** One provider answer: its clock (seconds) and the aircraft in it. */
final class Poll {
    final double now;
    final List<Sample> aircraft;

    Poll(double now, List<Sample> aircraft) {
        this.now = now;
        this.aircraft = aircraft;
    }
}
