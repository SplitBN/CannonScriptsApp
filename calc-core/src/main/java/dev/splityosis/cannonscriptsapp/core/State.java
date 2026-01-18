package dev.splityosis.cannonscriptsapp.core;

public record State(int tick, Vector3 pos, Vector3 vel) {

    @Override
    public String toString() {
        StringBuffer sb = new StringBuffer();
        sb.append("t: ").append(tick);
        sb.append(", pos: ").append(pos);
        sb.append(", vel: ").append(vel);
        return sb.toString();
    }
}