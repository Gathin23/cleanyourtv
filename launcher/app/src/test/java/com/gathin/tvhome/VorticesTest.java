package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class VorticesTest {
    @Test
    public void aJetGoesTheWayItWasShot() {
        for (int k = 0; k < 8; k++) {
            float angle = k * 0.785f;
            Vortices v = new Vortices(new Random(k));
            v.jet(0.9f, 0.5f, angle, 0.03f);
            for (int i = 0; i < 30; i++) v.update(1 / 60f, 1.78f);
            float dx = (v.data[0] + v.data[4]) / 2 - 0.9f;
            float dy = (v.data[1] + v.data[5]) / 2 - 0.5f;
            float along = dx * (float) Math.cos(angle) + dy * (float) Math.sin(angle);
            float across = Math.abs(-dx * (float) Math.sin(angle) + dy * (float) Math.cos(angle));
            assertTrue(k + ": " + along + " " + across, along > 0.02f && across < along * 0.3f);
        }
    }

    @Test
    public void itStaysFiniteAndAboutInThePicture() {
        Random r = new Random(3);
        Vortices v = new Vortices(r);
        for (int i = 0; i < 60 * 120; i++) {
            if (i % 12 == 0) v.jet(r.nextFloat() * 1.78f, r.nextFloat(), r.nextFloat() * 6.28f, 0.04f);
            v.update(1 / 60f, 1.78f);
            for (float x : v.data) assertFalse(Float.isNaN(x) || Float.isInfinite(x));
            for (int k = 0; k < Vortices.MAX; k++) assertTrue(v.data[k * 4] > -0.2f && v.data[k * 4] < 2f);
        }
    }
}
