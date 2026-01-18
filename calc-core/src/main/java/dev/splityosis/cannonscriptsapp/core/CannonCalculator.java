package dev.splityosis.cannonscriptsapp.core;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
public class CannonCalculator {

    private Vector3 powerPos, powerVel, projPos, projVel;
    private Integer powerAmount, webTick;
    private Double floorY, ceilingY, obstruction, positiveXWall, negativeXWall, positiveZWall, negativeZWall;
    private boolean wallOnlyForSwing = false;
    private boolean isPowerFloating = false;
    private double drag = 0.98F, gravity = 0.04F;

    public CannonCalculator() {
        power(0, 0, 0, 0, 0, 0);
        powerAmount(0);
    }

    public CannonCalculator power(double px, double py, double pz, double vx, double vy, double vz) {
        return power(new Vector3(px, py, pz), new Vector3(vx, vy, vz));
    }

    public CannonCalculator power(double px, double py, double pz) {
        return power(px, py, pz, 0, 0, 0);
    }

    public CannonCalculator power(Vector3 pos) {
        this.powerPos = pos;
        this.powerVel = new Vector3(0, 0, 0);
        return this;
    }

    public CannonCalculator power(Vector3 pos, Vector3 vel) {
        this.powerPos = pos;
        this.powerVel = vel;
        return this;
    }

    public CannonCalculator power(State state) {
        this.powerPos = state.pos();
        this.powerVel = state.vel();
        return this;
    }

    public CannonCalculator projectile(double bx, double by, double bz, double bvx, double bvy, double bvz) {
        return projectile(new Vector3(bx, by, bz), new Vector3(bvx, bvy, bvz));
    }

    public CannonCalculator projectile(double bx, double by, double bz) {
        return projectile(bx, by, bz, 0, 0, 0);
    }

    public CannonCalculator projectile(Vector3 pos) {
        this.projPos = pos;
        this.projVel = new Vector3(0, 0, 0);
        return this;
    }

    public CannonCalculator projectile(State state) {
        this.projPos = state.pos();
        this.projVel = state.vel();
        return this;
    }

    public CannonCalculator projectile(Vector3 pos, Vector3 vel) {
        this.projPos = pos;
        this.projVel = vel;
        return this;
    }

    public CannonCalculator powerAmount(int amt) {
        this.powerAmount = amt;
        return this;
    }

    public CannonCalculator webTick(Integer tick) {
        this.webTick = tick;
        return this;
    }

    public CannonCalculator floor(double y) {
        this.floorY = y;
        return this;

    }
    public CannonCalculator ceil(double y) {
        this.ceilingY = y;
        return this;
    }

    public CannonCalculator positiveXWall(double x) {
        this.positiveXWall = x;
        return this;
    }

    public CannonCalculator negativeXWall(double x) {
        this.negativeXWall = x;
        return this;
    }

    public CannonCalculator positiveZWall(double z) {
        this.positiveZWall = z;
        return this;
    }

    public CannonCalculator negativeZWall(double z) {
        this.negativeZWall = z;
        return this;
    }

    public CannonCalculator floatingPower(boolean s) {
        this.isPowerFloating = s;
        return this;
    }

    public CannonCalculator wallOnlyForSwing(boolean s) {
        this.wallOnlyForSwing = s;
        return this;
    }

    public CannonCalculator drag(double d) {
        this.drag = d;
        return this;
    }

    public CannonCalculator gravity(double g) {
        this.gravity = g;
        return this;
    }

    public CannonCalculator obstruction(double obstruction) {
        this.obstruction = (double) (float) obstruction;
        return this;
    }

    public List<State> simulate(int iterations) {
        double pX = powerPos.x(), pY = powerPos.y(), pZ = powerPos.z();
        double vPX = powerVel.x(), vPY = powerVel.y(), vPZ = powerVel.z();
        double bX = projPos.x(),  bY = projPos.y(),  bZ = projPos.z();
        double vBX = projVel.x(), vBY = projVel.y(), vBZ = projVel.z();

        List<State> traj = new ArrayList<>(iterations + 2);
        traj.add(new State(0, new Vector3(bX, bY, bZ), new Vector3(vBX, vBY, vBZ)));

        for (int i = 0; i < powerAmount; i++) {  // Px Py pz vPx vPy vpZ
            double swingX = pX + vPX;
            double swingY = pY + vPY;
            double swingZ = pZ + vPZ;
            if (isPowerFloating) swingY -= gravity;
            if (floorY != null && swingY < floorY) swingY = floorY;
            if (ceilingY != null && swingY > ceilingY) swingY = ceilingY;
            if (positiveXWall != null && swingX > positiveXWall) swingX = positiveXWall;
            if (negativeXWall != null && swingX < negativeXWall) swingX = negativeXWall;
            if (positiveZWall != null && swingZ > positiveZWall) swingZ = positiveZWall;
            if (negativeZWall != null && swingZ < negativeZWall) swingZ = negativeZWall;

            // How that one power affects the rest of the power
            double dx = pX - swingX;
            double dy = pY - swingY;
            double dz = pZ - swingZ;
            double dist = (double)(float)Math.sqrt(dx*dx + dy*dy + dz*dz);

            double exp = (dist >= 8 || dist == 0) ? 0 : ((1 - (dist / 8)) / dist);
            dx *= exp; dy *= exp; dz *= exp;
            vPX += dx;
            vPY += dy;
            vPZ += dz;
            // ---

            dx = bX - swingX;
            dy = bY - swingY;
            dz = bZ - swingZ;
            dist = (float)Math.sqrt(dx*dx + dy*dy + dz*dz);

            exp = ((dist >= 8 || dist == 0) ? 0 : ((1.0D - (dist / 8))) * (obstruction == null ? 1f : obstruction) / dist);

            dx *= exp;
            dy *= exp;
            dz *= exp;
            vBX += dx;
            vBY += dy;
            vBZ += dz;
        }

        boolean hitWeb = false;
        boolean onGround = false;

        for (int t = 1; t <= iterations + 1; t++) {
            vBY -= gravity;

            if (hitWeb) {
                vBX *= 0.25D;
                vBY *= 0.05F;
                vBZ *= 0.25D;
            }

            bX += vBX;
            bY += vBY;
            bZ += vBZ;

            if (floorY != null && bY < floorY) {
                bY = floorY;
                onGround = true;
                vBY = 0;
            }

            if (ceilingY != null && bY >= ceilingY) {
                bY = ceilingY;
                vBY = 0;
            }

            if (!wallOnlyForSwing) {
                if (positiveXWall != null && bX > positiveXWall) {
                    bX = positiveXWall;
                    vBX = 0;
                }

                if (negativeXWall != null && bX < negativeXWall) {
                    bX = negativeXWall;
                    vBX = 0;
                }

                if (positiveZWall != null && bZ > positiveZWall) {
                    bZ = positiveZWall;
                    vBZ = 0;
                }

                if (negativeZWall != null && bZ < negativeZWall) {
                    bZ = negativeZWall;
                    vBZ = 0;
                }
            }

            if (hitWeb) {
                vBX = 0;
                vBY = 0;
                vBZ = 0;
                hitWeb = false;
            }

            vBX *= drag;
            vBY *= drag;
            vBZ *= drag;

            if (onGround) {
                vBY = 0;
                vBX *= 0.7F;
                vBZ *= 0.7F;
            }

            traj.add(new State(t, new Vector3(bX, bY, bZ), new Vector3(vBX, vBY, vBZ)));

            if (Double.isNaN(pX) || Double.isNaN(pY) || Double.isNaN(pZ) ||
                    Double.isNaN(vPX) || Double.isNaN(vPY) || Double.isNaN(vPZ) ||
                    Double.isNaN(bX) || Double.isNaN(bY) || Double.isNaN(bZ) ||
                    Double.isNaN(vBX) || Double.isNaN(vBY) || Double.isNaN(vBZ)) {

                System.out.println("=== NaN detected ");
                System.out.printf("PowerPos: %.15f %.15f %.15f%n", pX, pY, pZ);
                System.out.printf("PowerVel: %.15f %.15f %.15f%n", vPX, vPY, vPZ);
                System.out.printf("ProjPos:  %.15f %.15f %.15f%n", bX, bY, bZ);
                System.out.printf("ProjVel:  %.15f %.15f %.15f%n", vBX, vBY, vBZ);
                throw new IllegalStateException("NaN encountered");
            }

            if (webTick != null && t - 1 == webTick)
                hitWeb = true;
        }
        return traj;
    }

    public double[][] simulateRaw(int iterations) {
        List<State> list = simulate(iterations);
        double[][] raw = new double[6][list.size()];
        for (int t = 0; t < list.size(); t++) {
            State s = list.get(t);
            raw[0][t] = s.pos().x();
            raw[1][t] = s.pos().y();
            raw[2][t] = s.pos().z();
            raw[3][t] = s.vel().x();
            raw[4][t] = s.vel().y();
            raw[5][t] = s.vel().z();
        }
        return raw;
    }

    public String simulateJSON(int iterations) {
        List<State> list = simulate(iterations);
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            State s = list.get(i);
            sb.append("{")
                    .append("\"tick\":").append(s.tick()).append(',')
                    .append("\"pos\":{")
                    .append("\"x\":").append(s.pos().x()).append(',')
                    .append("\"y\":").append(s.pos().y()).append(',')
                    .append("\"z\":").append(s.pos().z())
                    .append("},")
                    .append("\"vel\":{")
                    .append("\"x\":").append(s.vel().x()).append(',')
                    .append("\"y\":").append(s.vel().y()).append(',')
                    .append("\"z\":").append(s.vel().z())
                    .append("}}");
            if (i < list.size()-1) sb.append(',');
        }
        sb.append("]");
        return sb.toString();
    }

    private void validateBuilder(int iterations) {
        String missing = "";
        if (powerPos == null) missing += "powerPos, ";
        if (powerVel == null) missing += "powerVel, ";
        if (projPos == null) missing += "projPos, ";
        if (projVel == null) missing += "projVel, ";
        if (powerAmount == null) missing += "powerAmount, ";
        if (iterations < 0)  missing += "iterations<0, ";
        if (!missing.isEmpty())
            throw new IllegalStateException("Missing or invalid builder settings: " + missing.replaceAll(", $", ""));
    }
}