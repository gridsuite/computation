/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.utils;

import com.powsybl.iidm.criteria.AtLeastOneNominalVoltageCriterion;
import com.powsybl.iidm.criteria.IdentifiableCriterion;
import com.powsybl.iidm.criteria.VoltageInterval;
import com.powsybl.iidm.criteria.duration.IntervalTemporaryDurationCriterion;
import com.powsybl.iidm.criteria.duration.LimitDurationCriterion;
import com.powsybl.iidm.criteria.duration.PermanentDurationCriterion;
import com.powsybl.iidm.network.LimitType;
import com.powsybl.security.limitreduction.LimitReduction;
import org.apache.commons.lang3.Range;
import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;
import org.gridsuite.computation.error.ComputationBusinessErrorCode;
import org.gridsuite.computation.error.ComputationException;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class LimitReductionUtils {
    private LimitReductionUtils() {
    }

    public static List<LimitReductionsByVoltageLevel> createLimitReductions(
            List<LimitReductionsByVoltageLevel.VoltageLevel> voltageLevels,
            List<LimitReductionsByVoltageLevel.LimitDuration> limitDurations,
            List<List<Double>> values) {
        assertValidConfig(voltageLevels, limitDurations, values);
        List<LimitReductionsByVoltageLevel> reductions = new ArrayList<>(voltageLevels.size());
        for (int i = 0; i < voltageLevels.size(); i++) {
            List<Double> valuesByVoltageLevel = values.get(i);
            List<LimitReductionsByVoltageLevel.LimitReduction> temporary = new ArrayList<>(limitDurations.size());
            for (int j = 0; j < limitDurations.size(); j++) {
                temporary.add(LimitReductionsByVoltageLevel.LimitReduction.builder()
                        .limitDuration(limitDurations.get(j))
                        .reduction(valuesByVoltageLevel.get(j + 1))
                        .build());
            }
            reductions.add(LimitReductionsByVoltageLevel.builder()
                    .voltageLevel(voltageLevels.get(i))
                    .permanentLimitReduction(valuesByVoltageLevel.get(0))
                    .temporaryLimitReductions(temporary)
                    .build());
        }
        return reductions;
    }

    public static List<LimitReduction> toPowsyblLimitReductions(List<LimitReductionsByVoltageLevel> reductions) {
        return reductions.stream().flatMap(reduction -> {
            LimitReductionsByVoltageLevel.VoltageLevel voltageLevel = reduction.getVoltageLevel();
            IdentifiableCriterion criterion = new IdentifiableCriterion(new AtLeastOneNominalVoltageCriterion(
                    VoltageInterval.between(voltageLevel.getLowBound(), voltageLevel.getHighBound(), false, true)));
            List<LimitReduction> voltageLevelReductions = new ArrayList<>();
            voltageLevelReductions.add(createLimitReduction(criterion, new PermanentDurationCriterion(), reduction.getPermanentLimitReduction()));
            for (LimitReductionsByVoltageLevel.LimitReduction temporary : reduction.getTemporaryLimitReductions()) {
                LimitReductionsByVoltageLevel.LimitDuration duration = temporary.getLimitDuration();
                LimitDurationCriterion durationCriterion = duration.getHighBound() != null
                        ? IntervalTemporaryDurationCriterion.between(duration.getLowBound(), duration.getHighBound(), duration.isLowClosed(), duration.isHighClosed())
                        : IntervalTemporaryDurationCriterion.greaterThan(duration.getLowBound(), duration.isLowClosed());
                voltageLevelReductions.add(createLimitReduction(criterion, durationCriterion, temporary.getReduction()));
            }
            return voltageLevelReductions.stream();
        }).toList();
    }

    private static LimitReduction createLimitReduction(IdentifiableCriterion criterion, LimitDurationCriterion duration, double value) {
        return LimitReduction.builder(LimitType.CURRENT, value)
                .withNetworkElementCriteria(criterion)
                .withLimitDurationCriteria(duration)
                .build();
    }

    private static void assertValidConfig(List<LimitReductionsByVoltageLevel.VoltageLevel> voltageLevels,
                                          List<LimitReductionsByVoltageLevel.LimitDuration> limitDurations,
                                          List<List<Double>> values) {
        if (voltageLevels.isEmpty()) {
            throw configError("No configuration for voltage levels");
        }
        if (limitDurations.isEmpty()) {
            throw configError("No configuration for limit durations");
        }
        if (values.isEmpty() || values.get(0).isEmpty()) {
            throw configError("No values provided");
        }

        int numberOfValuesPerVoltageLevel = values.get(0).size();
        if (values.stream().anyMatch(valuesByVoltageLevel -> valuesByVoltageLevel.size() != numberOfValuesPerVoltageLevel)) {
            throw configError("Number of values for a voltage level is incorrect");
        }
        if (voltageLevels.size() < values.size()) {
            throw configError("Too many values provided for voltage levels");
        }
        if (voltageLevels.size() > values.size()) {
            throw configError("Not enough values provided for voltage levels");
        }
        if (limitDurations.size() < numberOfValuesPerVoltageLevel - 1) {
            throw configError("Too many values provided for limit durations");
        }
        if (limitDurations.size() > numberOfValuesPerVoltageLevel - 1) {
            throw configError("Not enough values provided for limit durations");
        }
        if (values.stream().flatMap(List::stream).anyMatch(value -> !Range.of(0.0, 1.0).contains(value))) {
            throw configError("Value not between 0 and 1");
        }
    }

    private static ComputationException configError(String message) {
        return new ComputationException(ComputationBusinessErrorCode.LIMIT_REDUCTION_CONFIG_ERROR, message);
    }
}
