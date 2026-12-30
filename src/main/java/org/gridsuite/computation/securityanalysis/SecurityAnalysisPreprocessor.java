/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.securityanalysis;

import com.powsybl.contingency.Contingency;
import com.powsybl.contingency.violations.LimitViolationFilter;
import com.powsybl.security.SecurityAnalysisParameters;
import com.powsybl.security.SecurityAnalysisRunParameters;
import com.powsybl.security.limitreduction.LimitReduction;

import java.util.List;
import java.util.Objects;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class SecurityAnalysisPreprocessor {
    private SecurityAnalysisPreprocessor() {
    }

    public static SecurityAnalysisRunParameters prepareRunParameters(SecurityAnalysisParameters parameters,
                                                                     List<LimitReduction> limitReductions) {
        return new SecurityAnalysisRunParameters()
                .setSecurityAnalysisParameters(parameters)
                .setFilter(LimitViolationFilter.load())
                .setLimitReductions(limitReductions);
    }

    public static List<Contingency> filterContingencies(List<Contingency> contingencies) {
        return contingencies.stream().filter(Objects::nonNull).toList();
    }

}
