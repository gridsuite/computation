/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.utils;

import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;
import org.gridsuite.computation.error.ComputationException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
class LimitReductionUtilsTest {
    @Test
    void createsAndConvertsLimitReductions() {
        var voltageLevels = List.of(
                new LimitReductionsByVoltageLevel.VoltageLevel(400, 380, 420),
                new LimitReductionsByVoltageLevel.VoltageLevel(225, 200, 250));
        var durations = List.of(
                new LimitReductionsByVoltageLevel.LimitDuration(0, true, 10, false),
                new LimitReductionsByVoltageLevel.LimitDuration(10, true, null, false));

        List<LimitReductionsByVoltageLevel> reductions = LimitReductionUtils.createLimitReductions(
                voltageLevels, durations, List.of(List.of(0.8, 0.7, 0.6), List.of(0.9, 0.8, 0.7)));

        assertThat(reductions).hasSize(2);
        assertThat(reductions.get(0).getPermanentLimitReduction()).isEqualTo(0.8);
        assertThat(reductions.get(0).getTemporaryLimitReductions()).hasSize(2);
        assertThat(LimitReductionUtils.toPowsyblLimitReductions(reductions)).hasSize(6);
    }

    @Test
    void rejectsReductionValuesOutsideTheSupportedRange() {
        assertThatThrownBy(() -> LimitReductionUtils.createLimitReductions(
                List.of(new LimitReductionsByVoltageLevel.VoltageLevel(400, 380, 420)),
                List.of(new LimitReductionsByVoltageLevel.LimitDuration(0, true, null, false)),
                List.of(List.of(1.1, 0.8))))
                .isInstanceOf(ComputationException.class)
                .hasMessage("Value not between 0 and 1");
    }
}
