/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.loadflow;

import com.powsybl.contingency.violations.LimitViolation;
import com.powsybl.contingency.violations.LimitViolationType;
import com.powsybl.iidm.network.Branch;
import com.powsybl.iidm.network.Network;
import com.powsybl.loadflow.LoadFlowResult;
import com.powsybl.loadflow.LoadFlowResultImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
class LoadFlowPostprocessorTest {
    @Test
    void reportsConvergenceOnlyForTheMainComponent() {
        LoadFlowResult result = new LoadFlowResultImpl(true, Map.of(), "", List.of(new LoadFlowResultImpl.ComponentResultImpl(
                0, 0, LoadFlowResult.ComponentResult.Status.CONVERGED, 1, "", 0, 0)));

        assertThat(LoadFlowPostprocessor.isConverged(result)).isTrue();
    }

    @Test
    void rejectsNonConvergedResults() {
        LoadFlowResult result = new LoadFlowResultImpl(true, Map.of(), "", List.of(new LoadFlowResultImpl.ComponentResultImpl(
                0, 0, LoadFlowResult.ComponentResult.Status.NO_CALCULATION, 0, "", 0, 0)));

        assertThat(LoadFlowPostprocessor.isConverged(result)).isFalse();
    }

    @Test
    void enrichesCurrentLimitViolationWithoutSide() {
        String branchId = "line";
        Network network = mock(Network.class);
        Branch<?> branch = mock(Branch.class);
        when(network.getBranch(branchId)).thenReturn(branch);
        LimitViolation violation = mock(LimitViolation.class);
        when(violation.getSubjectId()).thenReturn(branchId);
        when(violation.getLimitType()).thenReturn(LimitViolationType.CURRENT);
        when(violation.getLimitName()).thenReturn("permanent");
        when(violation.getValue()).thenReturn(90.0);
        when(violation.getLimit()).thenReturn(100.0);

        var infos = LoadFlowPostprocessor.toLimitViolationInfos(violation, network);

        assertThat(infos.getSide()).isNull();
        assertThat(LoadFlowPostprocessor.getPatlLimit(infos, network)).isNull();
        assertThat(LoadFlowPostprocessor.calculateActualOverloadDuration(infos, network)).isNull();
        assertThat(LoadFlowPostprocessor.getNextLimitName(infos, network)).isNull();
    }
}
