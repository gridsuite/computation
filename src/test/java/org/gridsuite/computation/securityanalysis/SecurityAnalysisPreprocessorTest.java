/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.securityanalysis;

import com.powsybl.contingency.Contingency;
import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;
import org.gridsuite.computation.utils.LimitReductionUtils;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
class SecurityAnalysisPreprocessorTest {
    @Test
    void filtersMissingContingencies() {
        Contingency contingency = new Contingency("valid");

        assertThat(SecurityAnalysisPreprocessor.filterContingencies(Arrays.asList(null, contingency))).containsExactly(contingency);
    }

    @Test
    void expandsPermanentAndTemporaryLimitReductions() {
        LimitReductionsByVoltageLevel reduction = new LimitReductionsByVoltageLevel(
                new LimitReductionsByVoltageLevel.VoltageLevel(400, 380, 420), 0.8,
                List.of(new LimitReductionsByVoltageLevel.LimitReduction(0.7,
                        new LimitReductionsByVoltageLevel.LimitDuration(0, true, null, false))));

        assertThat(LimitReductionUtils.toPowsyblLimitReductions(List.of(reduction))).hasSize(2);
    }
}
