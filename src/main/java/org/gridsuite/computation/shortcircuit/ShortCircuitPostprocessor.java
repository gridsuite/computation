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
import com.powsybl.shortcircuit.Fault;
import com.powsybl.shortcircuit.FaultResult;
import com.powsybl.shortcircuit.ShortCircuitAnalysisResult;
import org.gridsuite.computation.dto.shortcircuit.EnrichedShortCircuitResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class ShortCircuitPostprocessor {
    private ShortCircuitPostprocessor() {
    }

    public static boolean hasNoShortCircuitData(ShortCircuitAnalysisResult result) {
        return result != null && !result.getFaultResults().isEmpty()
                && result.getFaultResults().stream().map(FaultResult::getStatus).allMatch(FaultResult.Status.NO_SHORT_CIRCUIT_DATA::equals);
    }

    public static EnrichedShortCircuitResult process(ShortCircuitAnalysisResult result, Network network, String busId) {
        Map<String, EnrichedShortCircuitResult.ShortCircuitLimit> limits = result == null ? Map.of()
                : getShortCircuitLimits(network, result.getFaultResults().stream().map(FaultResult::getFault).toList());
        return process(result, busId, limits);
    }

    public static EnrichedShortCircuitResult process(ShortCircuitAnalysisResult result, String busId,
                                                      Map<String, EnrichedShortCircuitResult.ShortCircuitLimit> limits) {
        return new EnrichedShortCircuitResult(result, busId, limits);
    }

    public static Map<String, EnrichedShortCircuitResult.ShortCircuitLimit> getShortCircuitLimits(Network network, List<Fault> faults) {
        Map<String, EnrichedShortCircuitResult.ShortCircuitLimit> limits = new HashMap<>();
        for (Fault fault : faults) {
            Bus bus = network.getBusView().getBus(fault.getId());
            if (bus != null) {
                IdentifiableShortCircuit<VoltageLevel> extension = bus.getVoltageLevel().getExtension(IdentifiableShortCircuit.class);
                limits.put(fault.getId(), new EnrichedShortCircuitResult.ShortCircuitLimit(bus.getVoltageLevel().getId(),
                        extension == null ? Double.NaN : extension.getIpMin(), extension == null ? Double.NaN : extension.getIpMax()));
            }
        }
        return limits;
    }
}
