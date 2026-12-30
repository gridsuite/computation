/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.dto.shortcircuit;

// DUPLICATED AND ADAPTED from private code should be removed
/**
 * @author Sylvain Bouzols <sylvain.bouzols at rte-france.com>
 */
public abstract class AbstractPowerElectronicsData {

    protected AbstractPowerElectronicsData() {
    }

    protected AbstractPowerElectronicsData(double alpha, double u0, double usMin, double usMax, Boolean active) {
        this.alpha = alpha;
        this.u0 = u0;
        this.usMin = usMin;
        this.usMax = usMax;
        this.active = active;
    }

    private double alpha;
    private double u0;
    private double usMin;
    private double usMax;
    // ADDED
    Boolean active = true;

    public double getAlpha() {
        return alpha;
    }

    public double getU0() {
        return u0;
    }

    public double getUsMin() {
        return usMin;
    }

    public double getUsMax() {
        return usMax;
    }

    // ADDED
    public Boolean isActive() {
        return active;
    }
}
