/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.loadflow;

import com.powsybl.commons.PowsyblException;
import com.powsybl.commons.config.PlatformConfig;
import com.powsybl.commons.extensions.Extension;
import com.powsybl.loadflow.LoadFlow;
import com.powsybl.loadflow.LoadFlowParameters;
import com.powsybl.loadflow.LoadFlowProvider;

import java.util.Map;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class LoadFlowPreprocessor {
    private LoadFlowPreprocessor() {
    }

    public static LoadFlowParameters prepareRunParameters(LoadFlowParameters parameters, boolean withRatioTapChangers) {
        return parameters.setTransformerVoltageControlOn(withRatioTapChangers);
    }

    public static LoadFlowParameters prepareParameters(LoadFlowParameters commonParameters, Map<String, String> specificParameters, String provider) {
        LoadFlowParameters parameters = commonParameters != null ? commonParameters : LoadFlowParameters.load();
        if (specificParameters == null || specificParameters.isEmpty()) {
            return parameters;
        }

        String providerName = provider != null ? provider : LoadFlow.find().getName();
        LoadFlowProvider loadFlowProvider = LoadFlowProvider.findAll().stream()
                .filter(candidate -> candidate.getName().equals(providerName))
                .findFirst().orElseThrow(() -> new PowsyblException("Loadflow provider not found " + providerName));
        Extension<LoadFlowParameters> extension = parameters.getExtensionByName(getParameterExtensionName(providerName));
        if (extension == null) {
            extension = loadFlowProvider.loadSpecificParameters(PlatformConfig.defaultConfig())
                    .orElseThrow(() -> new PowsyblException("Cannot load specific loadflow parameters for provider " + providerName));
            parameters.addExtension((Class) extension.getClass(), extension);
        }
        loadFlowProvider.updateSpecificParameters(extension, specificParameters);
        return parameters;
    }

    // TODO: remove this method when powsybl core will fix provider extension naming.
    private static String getParameterExtensionName(String providerName) {
        return switch (providerName) {
            case "OpenLoadFlow" -> "open-load-flow-parameters";
            case "DynaFlow" -> "DynaFlowParameters";
            case "Hades" -> "ADNLoadFlowParameters";
            default -> providerName;
        };
    }
}
