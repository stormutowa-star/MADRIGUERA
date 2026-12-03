package com.madriguera.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Geometria de la madriguera en coordenadas locales: f = hacia dentro (del tunel al salon), r = a la derecha, y = altura.
 * origin = bloque inferior de la puerta, a la altura del suelo del salon. Salon: f 1..11, r -6..6, y 0..4.
 * Tunel: escalones f = -1-k (k = 1..steps) bajando hacia el salon; la boca esta en f = -2-steps a la altura de la superficie.
 */
public record Burrow(BlockPos origin, Direction fwd, int steps) {
    public static final int ELDER = 0;
    public static final int MOTHER = 1;
    public static final int KID = 2;
    /** Nerea, la muchacha (no es nutria, pero es un actor mas del ECS). */
    public static final int GIRL = 4;
    /** Iker, el hermano de Nerea (capitulo 2). Mismo numero que el hablante Script.IKER. */
    public static final int IKER = 7;
    /** Anselmo, el farero (capitulo 3). Mismo numero que el hablante Script.ANSELMO. */
    public static final int ANSELMO = 8;
    /** Lia Pardo, la nutria pequena del valle que llego sola a la torre (capitulo 5). Mismo numero que el hablante Script.PARDO. */
    public static final int PARDO = 9;

    public Direction right() {
        return fwd.getClockWise();
    }

    public BlockPos at(int f, int r, int y) {
        return origin.relative(fwd, f).relative(right(), r).above(y);
    }

    public int localF(BlockPos p) {
        return (p.getX() - origin.getX()) * fwd.getStepX() + (p.getZ() - origin.getZ()) * fwd.getStepZ();
    }

    public int localR(BlockPos p) {
        Direction r = right();
        return (p.getX() - origin.getX()) * r.getStepX() + (p.getZ() - origin.getZ()) * r.getStepZ();
    }

    public boolean inHall(BlockPos p) {
        int f = localF(p), r = localR(p), y = p.getY() - origin.getY();
        return f >= 1 && f <= 11 && r >= -6 && r <= 6 && y >= -1 && y <= 5;
    }

    /** Salon, rellano o escalera: cualquier sitio bajo techo de la madriguera. */
    public boolean underground(BlockPos p) {
        if (inHall(p)) {
            return true;
        }
        int f = localF(p), r = localR(p), y = p.getY() - origin.getY();
        return f >= -1 - steps && f <= 0 && r >= -1 && r <= 1 && y >= -1 && y <= -f + 3;
    }

    public BlockPos door() {
        return origin;
    }

    public BlockPos mouthInner() {
        return at(-2 - steps, 0, steps);
    }

    public BlockPos outside(int r) {
        return at(-4 - steps, r, steps);
    }

    /** Sitios junto a la chimenea (f = 11): abuelo y mama en el hogar de piedra, Pipo en la alfombra, Nerea al lado. */
    public BlockPos home(int role) {
        return switch (role) {
            case ELDER -> at(10, -2, 0);
            case MOTHER -> at(10, 2, 0);
            case GIRL -> at(8, 2, 0);
            default -> at(9, -1, 0);
        };
    }

    /** Al salir tras la Marea: delante de la puerta de fuera. */
    public BlockPos outsideSpot(int role) {
        return switch (role) {
            case ELDER -> outside(-1);
            case MOTHER -> outside(1);
            case GIRL -> at(-3 - steps, -1, steps); // dentro del recorte de delante de la puerta: siempre hay aire
            default -> outside(0);
        };
    }

    /** La radio, encima de la repisa de la chimenea. */
    public BlockPos radio() {
        return at(10, 0, 3);
    }

    /** El fuego (fogata dentro de la chimenea). */
    public BlockPos fire() {
        return at(11, 0, 0);
    }

    /** Encima del heno (las balas estan en (11,-6), (11,-5) y (10,-6)): Pipo se sube y se hace un ovillo. */
    public BlockPos hide() {
        return at(11, -5, 1);
    }

    /** El taburete junto al que se queda Nerea (su sitio, home(GIRL), es el suelo de al lado). */
    public BlockPos girlSeat() {
        return at(7, 2, 0);
    }

    /** Suelo libre junto al heno, desde donde Pipo salta encima. */
    public BlockPos hayFoot() {
        return at(10, -5, 0);
    }

    /** Capitulo 5: el agujero que dejo el abuelo al salir volando (centro, sobre la alfombra). */
    public BlockPos hole() {
        return at(6, 0, 5);
    }

    /** Capitulo 5: Nerea y Anselmo, de rodillas junto a Ruma (que esta en su sitio, home(MOTHER), junto a la chimenea). */
    public BlockPos nestSpot(int role) {
        return role == GIRL ? at(9, 2, 0) : at(9, 1, 0);
    }

    /** El telar de Ruma (pared derecha) y el suelo libre delante de el. */
    public BlockPos loom() {
        return at(10, 6, 0);
    }

    public BlockPos loomFront() {
        return at(10, 5, 0);
    }

    public Vec3 hallCenter() {
        return Vec3.atBottomCenterOf(at(6, 0, 0));
    }

    /** Cara inferior del techo del salon. */
    public double ceilY() {
        return origin.getY() + 5.0;
    }

    public Vec3 fwdVec() {
        return new Vec3(fwd.getStepX(), 0, fwd.getStepZ());
    }

    public Vec3 rightVec() {
        Direction r = right();
        return new Vec3(r.getStepX(), 0, r.getStepZ());
    }
}
