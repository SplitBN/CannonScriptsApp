package dev.splityosis.cannonscriptsapp.core;

import lombok.Setter;


@Setter
public final class Vector3 {

    private double x, y, z;

    public Vector3(double x, double y, double z) {
        this.x = x; this.y = y; this.z = z;
    }
    public Vector3 add(Vector3 o) {
        return new Vector3(x+o.x,   y+o.y,   z+o.z);
    }

    public Vector3 add(double x, double y, double z) {
        return new Vector3(x+this.x,   y+this.y,   z+this.z);
    }

    public Vector3 sub(Vector3 o)    { return new Vector3(x-o.x,   y-o.y,   z-o.z); }
    public Vector3 mul(double s)     { return new Vector3(x*s,     y*s,     z*s); }
    public Vector3 mul(double sx, double sy, double sz) {
        return new Vector3(x*sx, y*sy, z*sz);
    }
    public double length() {
        return Math.sqrt(x*x + y*y + z*z);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        sb.append("x: ").append(x);
        sb.append(", y: ").append(y);
        sb.append(", z: ").append(z);
        sb.append("]");
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vector3 v)) return false;
        return Double.doubleToRawLongBits(x) == Double.doubleToRawLongBits(v.x) && Double.doubleToRawLongBits(y) == Double.doubleToRawLongBits(v.y) && Double.doubleToRawLongBits(z) == Double.doubleToRawLongBits(v.z);
    }

    public boolean is1x1(boolean xCare, boolean yCare, boolean zCare) {

        if (xCare && !(decimalX() > 0.49f && decimalX() < 0.51f))
            return false;

        if (yCare && !(decimalY() > 0 && decimalY() < 0.2f))
            return false;

        if (zCare && !(decimalZ() > 0.49f && decimalZ() < 0.51f))
            return false;

        return true;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public double decimalX() {
        return x - Math.floor(x);
    }

    public double decimalY() {
        return y - Math.floor(y);
    }

    public double decimalZ() {
        return z - Math.floor(z);
    }

    public int blockX() {
        return (int) x;
    }

    public int blockY() {
        return (int) y;
    }

    public int blockZ() {
        return (int) z;
    }

    public Vector3 setX(double x) {
        this.x = x;
        return this;
    }

    public Vector3 setY(double y) {
        this.y = y;
        return this;
    }

    public Vector3 setZ(double z) {
        this.z = z;
        return this;
    }

    public double distanceSquared(Vector3 o) {
        double dx = x - o.x;
        double dy = y - o.y;
        double dz = z - o.z;
        return dx * dx + dy * dy + dz * dz;
    }
}