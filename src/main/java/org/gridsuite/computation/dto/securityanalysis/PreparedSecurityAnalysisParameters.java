/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.dto.securityanalysis;

import com.powsybl.security.SecurityAnalysisParameters;
import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;

import java.util.List;
import java.util.UUID;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public record PreparedSecurityAnalysisParameters(String provider, SecurityAnalysisParameters parameters,
                                                 List<UUID> contingencyListUuids,
                                                 List<LimitReductionsByVoltageLevel> limitReductions) {
}
