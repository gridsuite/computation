/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.shortcircuit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.powsybl.commons.PowsyblException;
import com.powsybl.commons.config.PlatformConfig;
import com.powsybl.commons.extensions.Extension;
import com.powsybl.iidm.network.Bus;
import com.powsybl.iidm.network.BusbarSection;
import com.powsybl.iidm.network.Identifiable;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.VoltageLevel;
import com.powsybl.iidm.network.extensions.IdentifiableShortCircuit;
import com.powsybl.shortcircuit.BusFault;
import com.powsybl.shortcircuit.Fault;
import com.powsybl.shortcircuit.ShortCircuitAnalysisProvider;
import com.powsybl.shortcircuit.ShortCircuitParameters;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class ShortCircuitPreprocessor {
    public static final String NODE_CLUSTER = "nodeCluster";
    public static final String NODE_CLUSTER_FILTER_IDS = "nodeClusterFilterIds";
    public static final String POWER_ELECTRONICS_CLUSTERS = "powerElectronicsClusters";

    private ShortCircuitPreprocessor() {
    }

    public static ShortCircuitParameters prepareParameters(ShortCircuitParameters commonParameters, Map<String, String> specificParameters,
                                                           String provider) {
        ShortCircuitParameters parameters = commonParameters != null ? commonParameters : ShortCircuitParameters.load();
        if (specificParameters == null || specificParameters.isEmpty()) {
            return parameters;
        }
        ShortCircuitAnalysisProvider analysisProvider = ShortCircuitAnalysisProvider.findAll().stream()
                .filter(candidate -> candidate.getName().equals(provider))
                .findFirst().orElseThrow(() -> new PowsyblException("Short circuit provider not found " + provider));
        Extension<ShortCircuitParameters> loadedExtension = analysisProvider.loadSpecificParameters(PlatformConfig.defaultConfig())
                .orElseThrow(() -> new PowsyblException("Cannot load specific short circuit parameters for provider " + provider));
        Extension<ShortCircuitParameters> extension = parameters.getExtension((Class) loadedExtension.getClass());
        if (extension == null) {
            extension = loadedExtension;
            parameters.addExtension((Class) extension.getClass(), extension);
        }
        analysisProvider.updateSpecificParameters(extension, specificParameters);
        return parameters;
    }

    public static ShortCircuitParameters prepareRunParameters(ShortCircuitParameters parameters, boolean withFortescueResult) {
        parameters.setWithFortescueResult(withFortescueResult);
        parameters.setDetailedReport(false);
        return parameters;
    }

    public static Map<String, String> normalizeSpecificParameters(Map<String, String> specificParameters, ObjectMapper objectMapper,
                                                                  Function<List<UUID>, Map<UUID, List<String>>> filterResolver,
                                                                  Function<List<UUID>, Map<UUID, List<String>>> busFilterResolver) {
        if (specificParameters == null) {
            return null;
        }
        Map<String, String> normalizedParameters = new HashMap<>(specificParameters);
        try {
            if (normalizedParameters.containsKey(POWER_ELECTRONICS_CLUSTERS)) {
                normalizedParameters.put(POWER_ELECTRONICS_CLUSTERS, objectMapper.writeValueAsString(
                        normalizePowerElectronicsClusters(normalizedParameters.get(POWER_ELECTRONICS_CLUSTERS), objectMapper, filterResolver)));
            }
            if (normalizedParameters.containsKey(NODE_CLUSTER_FILTER_IDS)) {
                List<UUID> filterIds = parseFilterIds(normalizedParameters.get(NODE_CLUSTER_FILTER_IDS), objectMapper).stream().distinct().toList();
                Map<UUID, List<String>> resolvedBuses = filterIds.isEmpty() ? Map.of() : busFilterResolver.apply(filterIds);
                List<UUID> missingFilters = filterIds.stream().filter(id -> resolvedBuses.get(id) == null).toList();
                if (!missingFilters.isEmpty()) {
                    throw new PowsyblException("Cannot resolve node cluster filters: " + missingFilters);
                }
                normalizedParameters.put(NODE_CLUSTER, filterIds.stream()
                        .map(resolvedBuses::get)
                        .flatMap(List::stream)
                        .distinct()
                        .collect(java.util.stream.Collectors.joining(", ")));
                normalizedParameters.remove(NODE_CLUSTER_FILTER_IDS);
            }
        } catch (JsonProcessingException exception) {
            throw new PowsyblException("Cannot normalize short circuit specific parameters", exception);
        }
        return normalizedParameters;
    }

    private static List<Object> normalizePowerElectronicsClusters(String rawClusters, ObjectMapper objectMapper,
                                                                  Function<List<UUID>, Map<UUID, List<String>>> filterResolver) throws JsonProcessingException {
        if (rawClusters == null) {
            return List.of();
        }
        JsonNode clusters = objectMapper.readTree(rawClusters);
        if (!clusters.isArray()) {
            throw new IllegalArgumentException("Power electronics clusters must be an array");
        }
        List<JsonNode> activeClusters = new ArrayList<>();
        List<UUID> filterIds = new ArrayList<>();
        for (JsonNode cluster : clusters) {
            if (cluster.path("active").asBoolean(true)) {
                activeClusters.add(cluster);
                filterIds.addAll(parseFilterIds(objectMapper.writeValueAsString(cluster.path("filters")), objectMapper));
            }
        }
        List<UUID> distinctFilterIds = filterIds.stream().distinct().toList();
        Map<UUID, List<String>> resolvedEquipments = distinctFilterIds.isEmpty() ? Map.of() : filterResolver.apply(distinctFilterIds);
        List<Object> normalizedClusters = new ArrayList<>(activeClusters.size());
        int index = 0;
        for (JsonNode cluster : activeClusters) {
            Map<String, Object> normalizedCluster = new HashMap<>();
            normalizedCluster.put("id", Integer.toString(index++));
            normalizedCluster.put("alpha", cluster.path("alpha").asDouble());
            normalizedCluster.put("u0", cluster.path("u0").asDouble());
            normalizedCluster.put("usMin", cluster.path("usMin").asDouble());
            normalizedCluster.put("usMax", cluster.path("usMax").asDouble());
            normalizedCluster.put("type", cluster.path("type").asText(null));
            Set<String> equipmentIds = new LinkedHashSet<>();
            for (UUID filterId : parseFilterIds(objectMapper.writeValueAsString(cluster.path("filters")), objectMapper)) {
                equipmentIds.addAll(resolvedEquipments.getOrDefault(filterId, List.of()));
            }
            normalizedCluster.put("equipmentIds", equipmentIds);
            normalizedClusters.add(normalizedCluster);
        }
        return normalizedClusters;
    }

    private static List<UUID> parseFilterIds(String json, ObjectMapper objectMapper) throws JsonProcessingException {
        JsonNode filters = objectMapper.readTree(json);
        if (!filters.isArray()) {
            throw new IllegalArgumentException("Filter IDs must be an array");
        }
        List<UUID> filterIds = new ArrayList<>();
        for (JsonNode filter : filters) {
            filterIds.add(UUID.fromString(filter.path("filterId").asText()));
        }
        return filterIds;
    }

    public static List<String> toBusViewIds(List<Identifiable<?>> identifiables) {
        return identifiables.stream().flatMap(identifiable -> {
            if (identifiable instanceof VoltageLevel voltageLevel) {
                return voltageLevel.getBusView().getBusStream();
            }
            if (identifiable instanceof BusbarSection busbarSection) {
                return java.util.stream.Stream.ofNullable(busbarSection.getTerminal().getBusView().getBus());
            }
            if (identifiable instanceof Bus bus) {
                Bus busView = bus.getVoltageLevel().getBusView().getBus(bus.getId());
                return java.util.stream.Stream.ofNullable(busView != null ? busView : bus.getVoltageLevel().getBusView().getMergedBus(bus.getId()));
            }
            throw new PowsyblException("Node cluster filter must select voltage levels, buses or busbar sections: " + identifiable.getId());
        }).map(Bus::getId).distinct().toList();
    }

    public static List<Fault> createAllBusFaults(Network network, Map<String, String> specificParameters) {
        return selectBusIds(network, specificParameters).stream()
                .map(busId -> new BusFault(busId, busId))
                .map(Fault.class::cast)
                .toList();
    }

    public static List<String> selectBusIds(Network network, Map<String, String> specificParameters) {
        List<String> nodeClusters = parseNodeClusters(specificParameters);
        return network.getBusView().getBusStream()
                .map(Bus::getId)
                .filter(busId -> nodeClusters.isEmpty() || nodeClusters.contains(busId))
                .toList();
    }

    public static List<String> findInconsistentVoltageLevels(Network network) {
        return network.getVoltageLevelStream()
                .filter(voltageLevel -> {
                    IdentifiableShortCircuit<VoltageLevel> extension = voltageLevel.getExtension(IdentifiableShortCircuit.class);
                    return extension != null && extension.getIpMin() > extension.getIpMax();
                })
                .map(VoltageLevel::getId)
                .toList();
    }

    public static List<String> parseNodeClusters(Map<String, String> specificParameters) {
        String rawNodeClusters = specificParameters == null ? null : specificParameters.get(NODE_CLUSTER);
        if (rawNodeClusters == null || rawNodeClusters.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(rawNodeClusters.split(",\\s*")).map(String::trim).filter(value -> !value.isEmpty()).toList();
    }
}
