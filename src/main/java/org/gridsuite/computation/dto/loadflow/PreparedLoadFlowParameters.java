/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.dto.loadflow;

import com.powsybl.loadflow.LoadFlowParameters;
import org.gridsuite.computation.dto.securityanalysis.LimitReductionsByVoltageLevel;

import java.util.List;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public record PreparedLoadFlowParameters(String provider, LoadFlowParameters parameters, Float limitReduction,
                                         List<LimitReductionsByVoltageLevel> limitReductions) {
    public PreparedLoadFlowParameters(String provider, LoadFlowParameters parameters) {
        this(provider, parameters, null, null);
    }
}
