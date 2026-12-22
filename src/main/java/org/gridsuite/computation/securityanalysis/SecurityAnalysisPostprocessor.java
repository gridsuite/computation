/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.securityanalysis;

import com.powsybl.iidm.network.Network;
import com.powsybl.security.SecurityAnalysisResult;
import org.gridsuite.computation.dto.securityanalysis.EnrichedSecurityAnalysisResultDTO;
import org.gridsuite.computation.dto.securityanalysis.LimitViolationEnrichmentDTO;
import org.gridsuite.computation.utils.ComputationResultUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
public final class SecurityAnalysisPostprocessor {
    private SecurityAnalysisPostprocessor() {
    }

    public static EnrichedSecurityAnalysisResultDTO process(SecurityAnalysisResult result, Network network) {
        var preContingencyResult = result.getPreContingencyResult();
        List<LimitViolationEnrichmentDTO> preContingencyEnrichment = preContingencyResult != null && preContingencyResult.getLimitViolationsResult() != null
                ? preContingencyResult.getLimitViolationsResult().getLimitViolations().stream().map(violation -> enrich(violation, network)).toList()
                : List.of();
        Map<String, List<LimitViolationEnrichmentDTO>> postContingencyEnrichment = new HashMap<>();
        if (result.getPostContingencyResults() != null) {
            result.getPostContingencyResults().forEach(postContingencyResult -> {
                List<LimitViolationEnrichmentDTO> enrichment = postContingencyResult.getLimitViolationsResult() == null
                        ? List.of()
                        : postContingencyResult.getLimitViolationsResult().getLimitViolations().stream().map(violation -> enrich(violation, network)).toList();
                postContingencyEnrichment.put(postContingencyResult.getContingency().getId(), enrichment);
            });
        }
        return EnrichedSecurityAnalysisResultDTO.builder()
                .result(result)
                .preContingencyEnrichment(preContingencyEnrichment)
                .postContingencyEnrichment(postContingencyEnrichment)
                .build();
    }

    private static LimitViolationEnrichmentDTO enrich(com.powsybl.contingency.violations.LimitViolation violation, Network network) {
        Double patlLimit = ComputationResultUtils.getPatlLimit(violation, network);
        return LimitViolationEnrichmentDTO.builder()
                .loading(ComputationResultUtils.computeLoading(violation, violation.getLimit()))
                .patlLimit(patlLimit)
                .patlLoading(ComputationResultUtils.computeLoading(violation, patlLimit))
                .nextLimitName(ComputationResultUtils.getNextLimitName(violation, network))
                .locationId(ComputationResultUtils.getViolationLocationId(violation, network))
                .acceptableDuration(ComputationResultUtils.calculateActualOverloadDuration(violation, network))
                .upcomingAcceptableDuration(ComputationResultUtils.calculateUpcomingOverloadDuration(violation))
                .build();
    }
}
