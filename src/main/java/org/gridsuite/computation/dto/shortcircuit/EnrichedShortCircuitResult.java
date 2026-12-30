/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.dto.shortcircuit;

import com.powsybl.shortcircuit.ShortCircuitAnalysisResult;

import java.util.Map;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public record EnrichedShortCircuitResult(ShortCircuitAnalysisResult result, String busId,
                                         Map<String, ShortCircuitLimit> shortCircuitLimits) {
    public record ShortCircuitLimit(String voltageLevelId, double ipMin, double ipMax) { }
}
