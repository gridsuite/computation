/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.securityanalysis;

import com.powsybl.contingency.Contingency;
import com.powsybl.contingency.violations.LimitViolationFilter;
import com.powsybl.iidm.criteria.AtLeastOneNominalVoltageCriterion;
import com.powsybl.iidm.criteria.IdentifiableCriterion;
import com.powsybl.iidm.criteria.VoltageInterval;
import com.powsybl.iidm.criteria.duration.IntervalTemporaryDurationCriterion;
import com.powsybl.iidm.criteria.duration.LimitDurationCriterion;
import com.powsybl.iidm.criteria.duration.PermanentDurationCriterion;
import com.powsybl.iidm.network.LimitType;
import com.powsybl.loadflow.LoadFlowParameters;
import com.powsybl.security.SecurityAnalysisParameters;
import com.powsybl.security.SecurityAnalysisRunParameters;
import com.powsybl.security.limitreduction.LimitReduction;
import org.gridsuite.computation.dto.securityanalysis.LimitReductionsByVoltageLevel;

import java.util.List;
import java.util.Objects;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class SecurityAnalysisPreprocessor {
    private SecurityAnalysisPreprocessor() {
    }

    public static SecurityAnalysisParameters prepareParameters(SecurityAnalysisParameters parameters, LoadFlowParameters loadFlowParameters) {
        parameters.setLoadFlowParameters(loadFlowParameters);
        return parameters;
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

    public static List<LimitReduction> createLimitReductions(List<LimitReductionsByVoltageLevel> values) {
        return values.stream().flatMap(value -> {
            LimitReductionsByVoltageLevel.VoltageLevel voltageLevel = value.getVoltageLevel();
            IdentifiableCriterion criterion = new IdentifiableCriterion(new AtLeastOneNominalVoltageCriterion(
                    VoltageInterval.between(voltageLevel.getLowBound(), voltageLevel.getHighBound(), false, true)));
            List<LimitReduction> permanent = List.of(createLimitReduction(criterion, new PermanentDurationCriterion(), value.getPermanentLimitReduction()));
            List<LimitReduction> temporary = value.getTemporaryLimitReductions().stream().map(reduction -> {
                LimitReductionsByVoltageLevel.LimitDuration duration = reduction.getLimitDuration();
                LimitDurationCriterion durationCriterion = duration.getHighBound() != null
                        ? IntervalTemporaryDurationCriterion.between(duration.getLowBound(), duration.getHighBound(), duration.isLowClosed(), duration.isHighClosed())
                        : IntervalTemporaryDurationCriterion.greaterThan(duration.getLowBound(), duration.isLowClosed());
                return createLimitReduction(criterion, durationCriterion, reduction.getReduction());
            }).toList();
            return java.util.stream.Stream.concat(permanent.stream(), temporary.stream());
        }).toList();
    }

    private static LimitReduction createLimitReduction(IdentifiableCriterion criterion, LimitDurationCriterion duration, double value) {
        return LimitReduction.builder(LimitType.CURRENT, value)
                .withNetworkElementCriteria(criterion)
                .withLimitDurationCriteria(duration)
                .build();
    }
}
