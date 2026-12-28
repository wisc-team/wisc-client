package com.wisc.client.ui;

import com.wisc.client.module.Widget;
import java.util.Locale;
import static com.wisc.client.module.Widget.*;

/** Session counters driven by received game events, with monotonic times in milliseconds. */
public final class GameEvents {
    private static final String[] COMPASS = {"East", "South", "West", "North"};
    private static final String[] RELATIVE = {"Front", "Right", "Behind", "Left"};
    private static final String[] AXES = {"+Z", "-X", "-Z", "+X"};
    private final WidgetReadout widgets;
    private int dealt, taken, pops, combo, lastTarget;
    private long lastHit, lastPop, damaged, actionUntil, titleUntil, lastUpdate, lastTick;
    private double average, latest;
    private boolean sampling, awaitingJump, jumping;

    GameEvents(WidgetReadout widgets) { this.widgets = widgets; }

    public void reset() {
        dealt = taken = pops = combo = 0;
        sampling = awaitingJump = jumping = false;
        average = latest = 0;
        actionUntil = titleUntil = 0;
    }

    public void time(long ticks, long now) {
        if (!widgets.enabled(TPS)) { sampling = false; return; }
        long delta = now - lastUpdate;
        if (sampling && ticks > lastTick && delta > 0 && delta < 10000) {
            latest = Math.min(20, (ticks - lastTick) * 1000.0 / delta);
            average = average == 0 ? latest : average * .75 + latest * .25;
        } else average = latest = 0;
        sampling = true;
        lastUpdate = now;
        lastTick = ticks;
    }

    public void message(Widget type, String text, long now) {
        if (!widgets.enabled(type)) return;
        long until = now + (widgets.mode(type) == 0 ? 3000 : 10000);
        if (type == TITLE) titleUntil = until;
        else actionUntil = until;
        if (text == null || text.isBlank()) widgets.put(type, null);
        else {
            int end = text.offsetByCodePoints(0, Math.min(96, text.codePointCount(0, text.length())));
            widgets.put(type, text.substring(0, end).replace('\n', ' ').replace('\r', ' '));
        }
    }

    public void pop(long now) { pops++; lastPop = now; }

    private long timeout() { return widgets.mode(COMBO) == 0 ? 2000 : 4000; }

    public void hit(int target, long now) {
        dealt++;
        combo = target == lastTarget && now - lastHit < timeout() ? combo + 1 : 1;
        lastTarget = target;
        lastHit = now;
    }

    public void hurt(boolean player, double dx, double dz, float yaw, long now) {
        if (player) taken++;
        combo = 0;
        damaged = now;
        awaitingJump = true;
        widgets.put(JUMP_RESET, null);
        if (dx == 0 && dz == 0) { widgets.put(DAMAGE_DIRECTION, null); return; }
        double angle = Math.toDegrees(Math.atan2(dz, dx));
        boolean relative = widgets.mode(DAMAGE_DIRECTION) == 0;
        int quadrant = Math.floorMod((int) Math.round((relative ? angle - yaw - 90 : angle) / 90), 4);
        widgets.put(DAMAGE_DIRECTION, (relative ? RELATIVE : COMPASS)[quadrant]);
    }

    public void jump(boolean down, long now) {
        long delay = now - damaged;
        if (awaitingJump && down && !jumping && delay >= 0 && delay <= 1000) {
            widgets.put(JUMP_RESET, widgets.mode(JUMP_RESET) == 0 ? delay + " ms" : Math.round(delay / 50.0) + " ticks");
            awaitingJump = false;
        }
        jumping = down;
    }

    void tick(long now, float yaw) {
        if (widgets.enabled(FDIRECTION)) {
            int index = Math.floorMod(Math.round(yaw / 90), 4);
            widgets.put(FDIRECTION, widgets.mode(FDIRECTION) == 0 ? AXES[index] : index);
        }
        if (widgets.enabled(PVP_STATS)) widgets.pair(PVP_STATS, dealt, taken, " / ");
        if (widgets.enabled(COMBO)) widgets.put(COMBO, now - lastHit >= timeout() ? 0 : combo);
        if (widgets.enabled(TOTEM_POPS)) widgets.put(TOTEM_POPS, widgets.mode(TOTEM_POPS) == 0 ? Integer.valueOf(pops)
                : pops > 0 && now - lastPop < 3000 ? Integer.valueOf(1) : null);
        if (now - damaged >= 2000) widgets.put(DAMAGE_DIRECTION, null);
        if (now - damaged >= 4000) widgets.put(JUMP_RESET, null);
        if (now >= actionUntil) widgets.put(ACTION_BAR, null);
        if (now >= titleUntil) widgets.put(TITLE, null);
        if (widgets.enabled(TPS)) {
            double value = widgets.mode(TPS) == 0 ? average : latest;
            widgets.put(TPS, !sampling || value == 0 || now - lastUpdate > 5000 ? "-" : String.format(Locale.ROOT, "%.1f", value));
        }
    }

    public void scoreboard(String title, Integer score) {
        String points = score == null ? "-" : score.toString();
        widgets.put(SCOREBOARD, title == null ? null : switch (widgets.mode(SCOREBOARD)) {
            case 1 -> title; case 2 -> points; default -> title + " " + points;
        });
    }

    public void boss(int count, String name, float health) {
        widgets.fraction(BOSS_BAR, widgets.mode(BOSS_BAR) == 2 ? -1 : health);
        String percent = Math.round(100 * health) + "%";
        widgets.put(BOSS_BAR, count == 0 ? null : switch (widgets.mode(BOSS_BAR)) {
            case 1 -> percent; case 2 -> count; default -> name + " " + percent;
        });
    }

    public void bearing(Widget type, double dx, double dz, double squaredDistance, float yaw) {
        if (squaredDistance < 0) { widgets.put(type, null); return; }
        int index = Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(dz, dx)) - yaw - 90) / 90), 4);
        String distance = Math.round(Math.sqrt(squaredDistance)) + " m";
        widgets.put(type, type == TEAM_DIRECTIONS && widgets.mode(type) == 1 ? distance : RELATIVE[index] + " " + distance);
    }
}
