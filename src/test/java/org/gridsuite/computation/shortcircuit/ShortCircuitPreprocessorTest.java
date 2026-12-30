/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.shortcircuit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.powsybl.commons.PowsyblException;
import com.powsybl.iidm.network.Bus;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.VoltageLevel;
import com.powsybl.iidm.network.extensions.IdentifiableShortCircuit;
import com.powsybl.shortcircuit.BusFault;
import com.powsybl.shortcircuit.Fault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
class ShortCircuitPreprocessorTest {
    @Test
    void parsesCommaSeparatedNodeClusters() {
        assertThat(ShortCircuitPreprocessor.parseNodeClusters(Map.of("nodeCluster", "bus1, bus2,  bus3")))
                .containsExactly("bus1", "bus2", "bus3");
        assertThat(ShortCircuitPreprocessor.parseNodeClusters(Map.of())).isEmpty();
    }

    @Test
    void createsFaultsOnlyForSelectedBuses() {
        Bus bus1 = proxy(Bus.class, Map.of("getId", "bus1"));
        Bus bus2 = proxy(Bus.class, Map.of("getId", "bus2"));
        Network.BusView busView = proxy(Network.BusView.class, Map.of("getBusStream", Stream.of(bus1, bus2)));
        Network network = proxy(Network.class, Map.of("getBusView", busView));

        List<Fault> faults = ShortCircuitPreprocessor.createAllBusFaults(network, Map.of("nodeCluster", "bus2"));

        assertThat(faults).singleElement().isInstanceOf(BusFault.class).extracting(Fault::getId).isEqualTo("bus2");
    }

    @Test
    void findsVoltageLevelsWithInconsistentShortCircuitBounds() {
        IdentifiableShortCircuit<VoltageLevel> extension = proxy(IdentifiableShortCircuit.class,
                Map.of("getIpMin", 30.0, "getIpMax", 20.0));
        VoltageLevel invalid = proxy(VoltageLevel.class, Map.of("getId", "invalid", "getExtension", extension));
        Map<String, Object> validValues = new HashMap<>();
        validValues.put("getId", "valid");
        validValues.put("getExtension", null);
        VoltageLevel valid = proxy(VoltageLevel.class, validValues);
        Network network = proxy(Network.class, Map.of("getVoltageLevelStream", Stream.of(invalid, valid)));

        assertThat(ShortCircuitPreprocessor.findInconsistentVoltageLevels(network)).containsExactly("invalid");
    }

    @Test
    void normalizesFilterBackedSpecificParametersUsingTheProvidedResolver() throws Exception {
        UUID filterId = UUID.randomUUID();
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, String> specificParameters = Map.of(
                ShortCircuitPreprocessor.POWER_ELECTRONICS_CLUSTERS,
                "[{\"alpha\":2.0,\"u0\":90.0,\"usMin\":10.0,\"usMax\":40.0,\"type\":\"HVDC\",\"filters\":[{\"filterId\":\"" + filterId + "\"}]}]",
                ShortCircuitPreprocessor.NODE_CLUSTER_FILTER_IDS,
                "[{\"filterId\":\"" + filterId + "\",\"filterName\":\"buses\"}]");
        Map<String, String> normalized = ShortCircuitPreprocessor.normalizeSpecificParameters(specificParameters, objectMapper,
                ids -> Map.of(filterId, List.of("eq1", "eq2")),
                ids -> Map.of(filterId, List.of("bus1", "bus2")));

        assertThat(normalized).doesNotContainKey(ShortCircuitPreprocessor.NODE_CLUSTER_FILTER_IDS)
                .containsEntry(ShortCircuitPreprocessor.NODE_CLUSTER, "bus1, bus2");
        JsonNode clusters = objectMapper.readTree(normalized.get(ShortCircuitPreprocessor.POWER_ELECTRONICS_CLUSTERS));
        assertThat(clusters.get(0).get("id").asText()).isEqualTo("0");
        assertThat(clusters.get(0).get("equipmentIds").toString()).contains("eq1", "eq2");
    }

    @Test
    void toleratesNodeClusterFilterThatResolvesToNoBuses() {
        UUID filterId = UUID.randomUUID();
        Map<String, String> parameters = Map.of(ShortCircuitPreprocessor.NODE_CLUSTER_FILTER_IDS,
                "[{\"filterId\":\"" + filterId + "\"}]");

        Map<String, String> normalized = ShortCircuitPreprocessor.normalizeSpecificParametersInPlace(
                new HashMap<>(parameters), new ObjectMapper(), ids -> Map.of(), ids -> Map.of());

        assertThat(normalized).containsEntry(ShortCircuitPreprocessor.NODE_CLUSTER, "")
                .doesNotContainKey(ShortCircuitPreprocessor.NODE_CLUSTER_FILTER_IDS);
    }

    @Test
    void rejectsMissingNodeClusterFilterForMonitorCaller() {
        UUID filterId = UUID.randomUUID();
        Map<String, String> parameters = Map.of(ShortCircuitPreprocessor.NODE_CLUSTER_FILTER_IDS,
                "[{\"filterId\":\"" + filterId + "\"}]");

        assertThatThrownBy(() -> ShortCircuitPreprocessor.normalizeSpecificParameters(parameters, new ObjectMapper(), ids -> Map.of(), ids -> Map.of()))
                .isInstanceOf(PowsyblException.class).hasMessageContaining(filterId.toString());
    }

    @Test
    void rejectsMalformedNodeClusterFilters() {
        assertThatThrownBy(() -> ShortCircuitPreprocessor.normalizeSpecificParameters(
                Map.of(ShortCircuitPreprocessor.NODE_CLUSTER_FILTER_IDS, "["), new ObjectMapper(), ids -> Map.of(), ids -> Map.of()))
                .isInstanceOf(PowsyblException.class).hasMessageContaining("Cannot normalize");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[{\"type\":\"INVALID\",\"filters\":[]}]",
        "[{\"type\":\"HVDC\",\"alpha\":\"invalid\",\"filters\":[]}]"
    })
    void rejectsMalformedPowerElectronicsClusters(String clusters) {
        ObjectMapper mapper = new ObjectMapper();
        Map<String, String> parameters = Map.of(ShortCircuitPreprocessor.POWER_ELECTRONICS_CLUSTERS, clusters);

        assertThatThrownBy(() -> ShortCircuitPreprocessor.normalizeSpecificParameters(parameters, mapper, ids -> Map.of(), ids -> Map.of()))
                .isInstanceOf(PowsyblException.class)
                .hasMessageContaining("Cannot normalize");
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Map<String, Object> values) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> values.get(method.getName()));
    }
}
