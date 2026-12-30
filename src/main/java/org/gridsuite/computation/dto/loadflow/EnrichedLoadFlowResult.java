/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.dto.loadflow;

import com.powsybl.loadflow.LoadFlowResult;
import java.util.List;
import java.util.Map;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public record EnrichedLoadFlowResult(LoadFlowResult result, List<ComponentCalculatedInfos> componentInfos,
                                     List<LimitViolationInfos> limitViolations, List<CountryAdequacy> countryAdequacies,
                                     Map<String, List<Exchange>> exchanges) {
    public record ComponentCalculatedInfos(int connectedComponentNum, int synchronousComponentNum, double consumptions,
                                           double generations, double exchanges, double losses) { }
}
