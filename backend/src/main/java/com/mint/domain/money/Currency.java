package com.mint.domain.money;

/**
 * Currencies MINT supports, each with the number of minor-unit decimal
 * places ("scale") monetary amounts in that currency are stored and
 * rounded to. Scales follow ISO 4217 (e.g. JPY has no minor unit; the
 * rest here use 2). Any arithmetic result on a {@link Money} is rounded
 * to this scale immediately — there is never an "unrounded" monetary
 * value floating around the system.
 */
public enum Currency {
    EUR(2),
    USD(2),
    GBP(2),
    CHF(2),
    JPY(0),
    HUF(2);

    private final int minorUnitScale;

    Currency(int minorUnitScale) {
        this.minorUnitScale = minorUnitScale;
    }

    public int minorUnitScale() {
        return minorUnitScale;
    }
}
