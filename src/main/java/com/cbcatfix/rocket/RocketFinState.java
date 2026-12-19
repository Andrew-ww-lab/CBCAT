package com.cbcatfix.rocket;

/** Left and right are relative to the rack when viewed from its rear. */
public enum RocketFinState {
    OPEN, FOLDED, RACK, RACK_LEFT, RACK_RIGHT, RACK_BOTH;

    static RocketFinState onRack(boolean left, boolean right) {
        if (left) return right ? RACK_BOTH : RACK_LEFT;
        return right ? RACK_RIGHT : RACK;
    }
}
