package com.dadu.dvdremote;

import android.content.Context;
import android.hardware.ConsumerIrManager;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends LG DVD player codes through the phone's IR blaster.
 *
 * LG DVD players use NEC-style codes: device 45 (0x2D) plus a one-byte command.
 * Different LG models want slightly different framing, so there are three
 * "code sets" to try. If the player does not respond, switch the code set in the app.
 *
 * Code list from IRDB (github.com/probonopd/irdb, LG/DVD Player/45,45.csv).
 */
public class IrSender {

    // Command bytes
    public static final int POWER = 48;
    public static final int PLAY = 49;
    public static final int REWIND = 50;
    public static final int FORWARD = 51;
    public static final int NEXT = 52;
    public static final int PREV = 53;
    public static final int OPEN_CLOSE = 54;
    public static final int PAUSE = 56;
    public static final int STOP = 57;
    public static final int DISPLAY = 58;
    public static final int RETURN = 69;
    public static final int CLEAR = 70;
    public static final int UP = 71;
    public static final int DOWN = 72;
    public static final int TITLE = 74;
    public static final int MENU = 75;
    public static final int AUDIO = 79;
    public static final int SUBTITLE = 80;
    public static final int RANDOM = 81;
    public static final int REPEAT = 83;
    public static final int SETUP = 86;
    public static final int ENTER = 88;
    public static final int LEFT = 89;
    public static final int RIGHT = 90;

    /** Digits 0..9 -> command byte. 1..9 are 59..67, 0 is 68. */
    public static int digit(int d) {
        return d == 0 ? 68 : 58 + d;
    }

    private static final int FREQ = 38000;
    private static final int UNIT = 560;      // microseconds
    private static final int FRAME = 108000;  // one NEC frame lasts 108 ms

    public static final int CODE_SETS = 3;

    private final ConsumerIrManager ir;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private int codeSet = 0;

    public IrSender(Context ctx) {
        ir = (ConsumerIrManager) ctx.getSystemService(Context.CONSUMER_IR_SERVICE);
    }

    public boolean available() {
        return ir != null && ir.hasIrEmitter();
    }

    public void setCodeSet(int set) {
        codeSet = set;
    }

    /** Sends one command in the background. */
    public void send(final int command) {
        if (!available()) return;
        final int[] pattern = buildPattern(codeSet, command);
        worker.execute(new Runnable() {
            @Override public void run() {
                try {
                    ir.transmit(FREQ, pattern);
                } catch (RuntimeException ignored) {
                    // Some phones throw if the blaster is busy; just drop that press.
                }
            }
        });
    }

    /** Sends several commands one after another, with a pause between them (for typing song numbers). */
    public void sendSequence(final int[] commands, final int gapMs) {
        if (!available()) return;
        final int set = codeSet;
        worker.execute(new Runnable() {
            @Override public void run() {
                for (int c : commands) {
                    try {
                        ir.transmit(FREQ, buildPattern(set, c));
                        Thread.sleep(gapMs);
                    } catch (InterruptedException e) {
                        return;
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        });
    }

    /**
     * Code set 0: NECx framing (4.5 ms leader), address 2D 2D. This is what IRDB lists for LG DVD.
     * Code set 1: standard NEC framing (9 ms leader), address 2D D2.
     * Code set 2: standard NEC framing (9 ms leader), address 2D 2D.
     */
    static int[] buildPattern(int set, int command) {
        int leader = (set == 0) ? 4500 : 9000;
        int addr = 0x2D;
        int sub = (set == 1) ? (~0x2D & 0xFF) : 0x2D;
        int cmd = command & 0xFF;
        int[] bytes = {addr, sub, cmd, ~cmd & 0xFF};

        List<Integer> p = new ArrayList<>();
        p.add(leader);
        p.add(4500);
        for (int b : bytes) {
            for (int i = 0; i < 8; i++) {           // least significant bit first
                p.add(UNIT);
                p.add(((b >> i) & 1) == 1 ? UNIT * 3 : UNIT);
            }
        }
        p.add(UNIT);                               // stop bit

        int total = 0;
        for (int v : p) total += v;
        p.add(Math.max(FRAME - total, 10000));     // quiet gap to finish the frame

        int[] out = new int[p.size()];
        for (int i = 0; i < out.length; i++) out[i] = p.get(i);
        return out;
    }
}
