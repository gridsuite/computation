/**
 * Copyright (c) 2023, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.dto.loadflow;

import com.powsybl.contingency.violations.LimitViolationType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
@SuperBuilder
@NoArgsConstructor
@Getter
@Setter
public class LimitViolationInfos {
    private String subjectId;

    private String locationId;

    private Double limit;

    private String limitName;

    private String nextLimitName;

    private Integer actualOverloadDuration;

    private Integer upComingOverloadDuration;

    private Double overload;

    private Double patlLimit;

    private Double patlOverload;

    private Double value;

    private String side;

    private LimitViolationType limitType;

}
