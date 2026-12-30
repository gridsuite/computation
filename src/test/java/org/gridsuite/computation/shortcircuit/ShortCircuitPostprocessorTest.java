/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.shortcircuit;

import com.powsybl.iidm.network.Bus;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.VoltageLevel;
import com.powsybl.iidm.network.extensions.IdentifiableShortCircuit;
import com.powsybl.shortcircuit.BusFault;
import com.powsybl.shortcircuit.FailedFaultResult;
import com.powsybl.shortcircuit.Fault;
import com.powsybl.shortcircuit.FaultResult;
import com.powsybl.shortcircuit.ShortCircuitAnalysisResult;
import org.gridsuite.computation.dto.shortcircuit.EnrichedShortCircuitResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
class ShortCircuitPostprocessorTest {
    @Test
    void flagsResultWhenEveryFaultHasNoShortCircuitData() {
        FaultResult first = new FailedFaultResult(new BusFault("bus1", "bus1"), FaultResult.Status.NO_SHORT_CIRCUIT_DATA);
        FaultResult second = new FailedFaultResult(new BusFault("bus2", "bus2"), FaultResult.Status.NO_SHORT_CIRCUIT_DATA);
        ShortCircuitAnalysisResult result = new ShortCircuitAnalysisResult(List.of(first, second));

        assertThat(ShortCircuitPostprocessor.hasNoShortCircuitData(result)).isTrue();
    }

    @Test
    void doesNotFlagEmptyResult() {
        ShortCircuitAnalysisResult result = new ShortCircuitAnalysisResult(List.of());

        assertThat(ShortCircuitPostprocessor.hasNoShortCircuitData(result)).isFalse();
    }

    @Test
    void enrichesFaultsWithBusVoltageLevelAndShortCircuitLimits() {
        Network network = mock(Network.class);
        Network.BusView busView = mock(Network.BusView.class);
        Bus bus = mock(Bus.class);
        VoltageLevel voltageLevel = mock(VoltageLevel.class);
        IdentifiableShortCircuit<VoltageLevel> extension = mock(IdentifiableShortCircuit.class);
        when(network.getBusView()).thenReturn(busView);
        when(busView.getBus("bus1")).thenReturn(bus);
        when(bus.getVoltageLevel()).thenReturn(voltageLevel);
        when(voltageLevel.getId()).thenReturn("VL1");
        when(voltageLevel.getExtension(IdentifiableShortCircuit.class)).thenReturn(extension);
        when(extension.getIpMin()).thenReturn(10.5);
        when(extension.getIpMax()).thenReturn(200.0);
        List<Fault> faults = List.of(new BusFault("fault1", "bus1"), new BusFault("missing", "missing"));
        List<FaultResult> faultResults = faults.stream()
                .map(fault -> (FaultResult) new FailedFaultResult(fault, FaultResult.Status.NO_SHORT_CIRCUIT_DATA)).toList();
        ShortCircuitAnalysisResult result = new ShortCircuitAnalysisResult(faultResults);
        Map<String, EnrichedShortCircuitResult.ShortCircuitLimit> limits = ShortCircuitPostprocessor.getShortCircuitLimits(network, faults);

        EnrichedShortCircuitResult enriched = ShortCircuitPostprocessor.process(result, null, limits);

        assertThat(enriched.result()).isSameAs(result);
        assertThat(enriched.shortCircuitLimits()).containsEntry("fault1",
                new EnrichedShortCircuitResult.ShortCircuitLimit("VL1", 10.5, 200.0))
                .doesNotContainKey("missing");
    }
}
