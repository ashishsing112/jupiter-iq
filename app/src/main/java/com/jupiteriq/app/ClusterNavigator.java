package com.jupiteriq.app;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/**
 * Turn-by-turn on the scooter's cluster, from Google Maps' navigation notification. No Android types, so it is unit-tested.
 *
 * The frames are the ones TVS Connect sent on the 6 December 2026 capture ride (docs/JUPITER-IQ-NAVIGATION-RESEARCH.md):
 * {@code 5A 4E} with the numbers and arrow, then {@code 5B 4F} with 17 characters of text, once a second;
 * {@code 5B 63 "REACHED"} on arrival, and an empty pair about 8 s later to clear the display.
 * The heartbeat's write chain in {@link BleManager} asks {@link #next} for each frame, so both share one GATT queue.
 */
final class ClusterNavigator {
    // Arrows seen on the capture ride, from TVS Connect's getMMIv2PictogramIdsForCluster.
    static final int LEFT = 0, RIGHT = 3, ARRIVE = 8;
    // In the same table but not yet seen on the cluster: 7 is most likely straight on, 73 a U-turn.
    static final int STRAIGHT = 7, U_TURN = 73;
    // From TVS Connect's 10 Dec 2026 ride: sharp left 1, slight left 2, roundabout 67 (its map ids, passed to the
    // cluster unchanged). Slight right 5 is the table's mirror of slight left; sharp right has no number seen yet.
    static final int SHARP_LEFT = 1, SLIGHT_LEFT = 2, SLIGHT_RIGHT = 5, ROUNDABOUT = 67;
    static final int TEXT_BYTES = 17;
    static final long PAIR_INTERVAL_MS = 1_000L, CLEAR_AFTER_ARRIVAL_MS = 8_000L;
    /** Maps updates its notification as the distance changes; this long without one means navigation is gone. */
    static final long STALE_MS = 5 * 60_000L;
    /** The route is treated as finished when navigation ends this close to the destination. */
    static final int ARRIVED_WITHIN_M = 100;

    /** The process-wide instance: Maps' notification listener feeds it, the heartbeat's write chain drains it. */
    static final ClusterNavigator SHARED = new ClusterNavigator();

    /** One state of Maps' guidance. */
    static final class Turn {
        final int toTurnM, minutesLeft, leftM, pictogram;
        final String instruction;
        /** False for "Head toward …" before the first GPS heading, and "Rerouting…": Maps gives no distance. */
        final boolean hasDistance;
        Turn(int toTurnM, String instruction, int minutesLeft, int leftM) { this(toTurnM, instruction, minutesLeft, leftM, true); }
        Turn(int toTurnM, String instruction, int minutesLeft, int leftM, boolean hasDistance) {
            this.toTurnM = toTurnM; this.instruction = instruction; this.minutesLeft = minutesLeft; this.leftM = leftM; this.hasDistance = hasDistance;
            pictogram = pictogram(instruction);
        }
        @Override public String toString() { return hasDistance ? toTurnM + " m · " + instruction : instruction; }
    }

    private static final Pattern DISTANCE = Pattern.compile("^\\s*([0-9][0-9.,]*)\\s*(km|m)\\b\\s*[·•\\-–]?\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLOCK = Pattern.compile("(\\d{1,2}):(\\d{2})\\s*([ap])?\\.?\\s*m?\\b", Pattern.CASE_INSENSITIVE);

    /**
     * Reads one Maps notification: title "130 m · Turn right onto MG Road", sub-text "Arrive 4:09 pm", and a progress bar
     * whose maximum is the route length in metres. A title with no distance, such as "Head toward Ring Road" before the
     * first GPS heading, gives a turn without one (see {@link #offer}). Null when there is no title.
     */
    static Turn parse(String title, String subText, int progress, int progressMax, Calendar now) {
        if (title == null || title.trim().isEmpty()) return null;
        int left = progressMax > 0 ? Math.max(0, progressMax - progress) : 0;
        Matcher m = DISTANCE.matcher(title);
        if (!m.matches()) return new Turn(0, title.trim(), minutesUntil(subText, now), left, false);
        int toTurn;
        try {
            String number = m.group(1);
            boolean km = m.group(2).equalsIgnoreCase("km");
            // "1.2 km" or "1,2 km"; "1,200 m" uses the comma for thousands.
            double value = Double.parseDouble(km ? number.replace(',', '.') : number.replace(",", ""));
            toTurn = (int) Math.round(km ? value * 1000 : value);
        } catch (NumberFormatException e) { return null; }
        String instruction = m.group(3).trim();
        return new Turn(toTurn, instruction, minutesUntil(subText, now), left);
    }

    /** Whole minutes from now to the clock time in "Arrive 4:09 pm" or "Arrive 16:09"; 0 when there is none. */
    static int minutesUntil(String subText, Calendar now) {
        if (subText == null) return 0;
        Matcher m = CLOCK.matcher(subText);
        if (!m.find()) return 0;
        int hour = Integer.parseInt(m.group(1)), minute = Integer.parseInt(m.group(2));
        if (m.group(3) != null) { hour %= 12; if (m.group(3).equalsIgnoreCase("p")) hour += 12; }
        if (hour > 23 || minute > 59) return 0;
        int nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int diff = hour * 60 + minute - nowMinutes;
        if (diff < -1) diff += 24 * 60; // arrives after midnight
        return Math.max(0, diff);
    }

    /** The cluster arrow for Maps' English instruction text. */
    static int pictogram(String instruction) {
        String s = instruction.toLowerCase(Locale.ROOT);
        if (s.contains("arriv") || s.contains("destination") || s.contains("will be on the")) return ARRIVE;
        if (s.contains("u-turn") || s.contains("u turn")) return U_TURN;
        if (s.contains("roundabout")) return ROUNDABOUT;
        if (s.contains("sharp left")) return SHARP_LEFT;
        if (s.contains("slight left")) return SLIGHT_LEFT;
        if (s.contains("slight right")) return SLIGHT_RIGHT;
        if (s.contains("left")) return LEFT;
        if (s.contains("right")) return RIGHT;
        return STRAIGHT;
    }

    static byte[] numbersFrame(int toTurnM, int minutesLeft, int leftM, int pictogram, String text) {
        int toTurn = Math.min(Math.max(toTurnM, 0), 0xFFFF), minutes = Math.min(Math.max(minutesLeft, 0), 0xFFFF);
        int left = Math.min(Math.max(leftM, 0), 0xFFFFFF);
        return new byte[]{
                0x5A, 0x4E,
                (byte) (toTurn >> 8), (byte) toTurn,
                (byte) (minutes >> 8), (byte) minutes,
                (byte) (left >> 16), (byte) (left >> 8), (byte) left,
                (byte) pictogram,
                (byte) (text.length() > TEXT_BYTES ? 2 : 1),
                1,                       // navigation flag: TVS Connect sent 01 throughout, even when clearing
                0, 0, 0, 0, 0, 0, 0,
                (byte) 0xFF
        };
    }

    static byte[] textFrame(String text) { return padded(0x4F, text); }

    static byte[] reachedFrame() { return padded(0x63, "REACHED"); }

    /** "5B id", up to 17 bytes of UTF-8 cut on a character boundary, zero padding, "FF". */
    private static byte[] padded(int id, String text) {
        byte[] out = new byte[20];
        out[0] = 0x5B; out[1] = (byte) id; out[19] = (byte) 0xFF;
        String t = text;
        byte[] bytes = t.getBytes(StandardCharsets.UTF_8);
        while (bytes.length > TEXT_BYTES) { t = t.substring(0, t.offsetByCodePoints(0, t.codePointCount(0, t.length()) - 1)); bytes = t.getBytes(StandardCharsets.UTF_8); }
        System.arraycopy(bytes, 0, out, 2, bytes.length);
        return out;
    }

    private Turn current;
    private long updatedAt, lastPairAt = Long.MIN_VALUE / 2, clearAt = -1;
    private final ArrayDeque<byte[]> queue = new ArrayDeque<>();

    /**
     * A notification from Maps. One without a distance is shown only when nothing is showing yet, so "Rerouting…"
     * leaves the last turn on the cluster while "Head toward …" at the start still appears.
     */
    synchronized void offer(Turn turn, long nowElapsed) { if (turn.hasDistance || current == null || !current.hasDistance) update(turn, nowElapsed); }

    /** A fresh notification from Maps. */
    synchronized void update(Turn turn, long nowElapsed) {
        boolean resumed = current == null;
        current = turn; updatedAt = nowElapsed; clearAt = -1;
        if (resumed) { queue.clear(); lastPairAt = Long.MIN_VALUE / 2; }
    }

    /** Maps' notification went away: arrived, or navigation was stopped. */
    synchronized void end(long nowElapsed) {
        if (current == null) return;
        boolean arrived = current.pictogram == ARRIVE || current.leftM <= ARRIVED_WITHIN_M;
        current = null; queue.clear();
        if (arrived) { queue.add(reachedFrame()); clearAt = nowElapsed + CLEAR_AFTER_ARRIVAL_MS; }
        else queueClear();
    }

    synchronized boolean active() { return current != null; }

    synchronized Turn current() { return current; }

    /** The next frame to write, or null when nothing is due. Called on every slot of the heartbeat's write chain. */
    synchronized byte[] next(long nowElapsed) {
        if (current != null && nowElapsed - updatedAt > STALE_MS) end(nowElapsed);
        if (clearAt >= 0 && nowElapsed >= clearAt) { clearAt = -1; queueClear(); }
        if (queue.isEmpty() && current != null && nowElapsed - lastPairAt >= PAIR_INTERVAL_MS) {
            lastPairAt = nowElapsed;
            queue.add(numbersFrame(current.toTurnM, current.minutesLeft, current.leftM, current.pictogram, current.instruction));
            queue.add(textFrame(current.instruction));
        }
        return queue.poll();
    }

    /** True while frames are waiting, so the write chain comes back quickly for the rest of the pair. */
    synchronized boolean pending() { return !queue.isEmpty() || current != null || clearAt >= 0; }

    /** As TVS Connect cleared it: empty text, then numbers all zero. */
    private void queueClear() {
        queue.add(textFrame(""));
        queue.add(numbersFrame(0, 0, 0, 0, ""));
    }
}
