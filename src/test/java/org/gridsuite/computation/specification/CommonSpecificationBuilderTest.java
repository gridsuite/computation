/**
 * Copyright (c) 2025, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.computation.specification;

import jakarta.persistence.criteria.*;
import org.gridsuite.computation.dto.ResourceFilterDTO;
import org.gridsuite.computation.utils.SpecificationUtils;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.hibernate.query.criteria.JpaFunction;
import org.hibernate.query.criteria.JpaPredicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.gridsuite.computation.dto.ResourceFilterDTO.DataType.*;
import static org.gridsuite.computation.dto.ResourceFilterDTO.Type.*;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommonSpecificationBuilderTest {

    UUID resUuid = UUID.randomUUID();
    CommonSpecificationBuilderTestImpl builder;
    CriteriaBuilder cb;
    HibernateCriteriaBuilder hibernateCb;
    Root<Object> root;
    Path<Object> path;
    Expression<String> exprString;
    Expression<Double> exprDouble;

    @BeforeEach
    void init() {
        builder = new CommonSpecificationBuilderTestImpl();
        hibernateCb = mock(HibernateCriteriaBuilder.class);
        cb = hibernateCb;
        root = mock(Root.class);
        path = mock(Path.class);
        exprString = mock(Expression.class);

        // Configure mocks' behavior
        when(root.get(anyString())).thenReturn(path);
        JpaPredicate mockedPredicate1 = mock(JpaPredicate.class);
        when(cb.equal(any(Path.class), any(UUID.class))).thenReturn(mockedPredicate1);
        when(path.get(anyString())).thenReturn(path);
        when(path.as(String.class)).thenReturn(exprString);
        when(path.as(Double.class)).thenReturn(exprDouble);
        doReturn(mock(JpaFunction.class)).when(cb).upper(exprString);
        when(exprString.as(String.class)).thenReturn(exprString);

        JpaPredicate mockedPredicate2 = mock(JpaPredicate.class);
        doReturn(mockedPredicate2).when(cb).or(any(Predicate[].class));
        doReturn(mockedPredicate2).when(cb).isTrue(nullable(Expression.class));
        doReturn(mockedPredicate2).when(cb).not(any(Predicate.class));
        when(cb.and(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(mockedPredicate2);
    }

    @Test
    void testResultUuidEquals() {
        when(root.get("resultId")).thenReturn(path);
        JpaPredicate mockedPredicate = mock(JpaPredicate.class);
        when(cb.equal(path, resUuid)).thenReturn(mockedPredicate);

        var specification = builder.resultUuidEquals(resUuid);
        assertNotNull(specification);
    }

    @Test
    void testBuildSpecification() {
        CriteriaQuery<?> cq = mock(CriteriaQuery.class);

        // test data
        List<ResourceFilterDTO> resourceFilters = List.of(
                new ResourceFilterDTO(TEXT, EQUALS, "dummyColumnValue", "dummyColumn"),
                new ResourceFilterDTO(TEXT, NOT_EQUAL, "dummyColumnValue", "dummyColumn"),
                new ResourceFilterDTO(TEXT, NOT_EQUAL, List.of("dummyColumnValue", "otherDummyColumnValue"), "dummyColumn"),
                new ResourceFilterDTO(TEXT, STARTS_WITH, "dum", "dummyColumn"),
                new ResourceFilterDTO(TEXT, IN, List.of("dummyColumnValue", "otherDummyColumnValue"), "dummyColumn"),
                new ResourceFilterDTO(TEXT, IN, List.of(), "dummyColumn"),
                new ResourceFilterDTO(TEXT, CONTAINS, "partialValue", "dummyColumn"),
                new ResourceFilterDTO(TEXT, CONTAINS, List.of("partialValue1", "partialValue2"), "dummyColumn"),
                new ResourceFilterDTO(NUMBER, LESS_THAN_OR_EQUAL, 100.0157, "dummyNumberColumn"),
                new ResourceFilterDTO(NUMBER, GREATER_THAN_OR_EQUAL, 10, "dummyNumberColumn", 0.1),
                new ResourceFilterDTO(NUMBER, NOT_EQUAL, 10, "parent.dummyNumberColumn"),
                new ResourceFilterDTO(NUMBER, EQUALS, 42.000, "dummyNumberColumn"),
                new ResourceFilterDTO(BOOLEAN, EQUALS, true, "dummyBooleanColumn"),
                new ResourceFilterDTO(BOOLEAN, NOT_EQUAL, false, "dummyBooleanColumn")
        );
        List<ResourceFilterDTO> resourceFiltersWithChildren = List.of(
                new ResourceFilterDTO(NUMBER, NOT_EQUAL, 10, "parent.dummyNumberColumn")
        );
        List<ResourceFilterDTO> emptyResourceFilters = List.of();

        var specification = builder.buildSpecification(resUuid, resourceFilters);
        assertNotNull(specification);
        Predicate predicate = specification.toPredicate(root, cq, cb);
        assertNotNull(predicate);

        var specificationWithChildren = builder.buildSpecification(resUuid, resourceFiltersWithChildren, false);
        assertNotNull(specificationWithChildren);
        Predicate predicateWithChildren = specificationWithChildren.toPredicate(root, cq, cb);
        assertNotNull(predicateWithChildren);

        var emptySpec = builder.buildSpecification(resUuid, emptyResourceFilters, false);
        assertNotNull(emptySpec);
        Predicate emptyPred = emptySpec.toPredicate(root, cq, cb);
        assertNotNull(emptyPred);
    }

    @Test
    void testInFilterUsesHibernateArrayParameter() {
        List<String> values = List.of("firstValue", "secondValue");

        JpaFunction<String> columnExpression = mock(JpaFunction.class);
        JpaFunction<String[]> arrayExpression = mock(JpaFunction.class);
        JpaFunction<Boolean> sqlExpression = mock(JpaFunction.class);
        doReturn(columnExpression).when(cb).upper(exprString);
        doReturn(arrayExpression).when(hibernateCb).value(any(String[].class));
        doReturn(sqlExpression).when(hibernateCb).sql("? = any(?)", Boolean.class, columnExpression, arrayExpression);

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, values, "dummyColumn")));

        ArgumentCaptor<String[]> valuesCaptor = ArgumentCaptor.forClass(String[].class);
        verify(hibernateCb).value(valuesCaptor.capture());
        assertArrayEquals(new String[]{"FIRSTVALUE", "SECONDVALUE"}, valuesCaptor.getValue());
        verify(hibernateCb).sql("? = any(?)", Boolean.class, columnExpression, arrayExpression);
        verify(cb).isTrue(sqlExpression);
    }

    @Test
    void testInFilterWithMoreThan65535ValuesUsesSingleHibernateArrayParameter() {
        List<String> values = IntStream.range(0, 70000)
            .mapToObj(index -> "value-" + index)
            .toList();

        JpaFunction<String> columnExpression = mock(JpaFunction.class);
        JpaFunction<String[]> arrayExpression = mock(JpaFunction.class);
        JpaFunction<Boolean> sqlExpression = mock(JpaFunction.class);
        doReturn(columnExpression).when(cb).upper(exprString);
        doReturn(arrayExpression).when(hibernateCb).value(any(String[].class));
        doReturn(sqlExpression).when(hibernateCb).sql("? = any(?)", Boolean.class, columnExpression, arrayExpression);

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, values, "dummyColumn")));

        ArgumentCaptor<String[]> valuesCaptor = ArgumentCaptor.forClass(String[].class);
        verify(hibernateCb).value(valuesCaptor.capture());
        assertArrayEquals(
            values.stream().map(String::toUpperCase).toArray(String[]::new),
            valuesCaptor.getValue());
        verify(hibernateCb).sql("? = any(?)", Boolean.class, columnExpression, arrayExpression);
        verify(cb).isTrue(sqlExpression);
    }

    @Test
    void testNotEqualFilterNegatesTheArrayPredicate() {
        List<String> values = List.of("firstValue", "secondValue");

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, NOT_EQUAL, values, "dummyColumn")));

        verify(hibernateCb).value(any(String[].class));
        verify(hibernateCb).not(any(Predicate.class));
    }

    @Test
    void testInFilterWithEmptyList() {
        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, List.of(), "dummyColumn")));

        verify(hibernateCb, never()).value(any(String[].class));
    }

    private Predicate toPredicate(ResourceFilterDTO filter) {
        CriteriaQuery<?> cq = mock(CriteriaQuery.class);
        Specification<Object> specification = builder.buildSpecification(resUuid, List.of(filter), false);
        assertNotNull(specification);
        return specification.toPredicate(root, cq, cb);
    }

    @Test
    void testBuildLimitViolationsSpecification() {
        List<ResourceFilterDTO> resourceFilters = List.of(
                new ResourceFilterDTO(NUMBER, NOT_EQUAL, 10, "dummyNumberColumn")
        );

        var specification = builder.buildLimitViolationsSpecification(List.of(resUuid), resourceFilters);
        assertNotNull(specification);
    }

    @Test
    void testInvalidResourceFilters() {
        UUID resultUuid = UUID.randomUUID();
        List<ResourceFilterDTO> textResourceFilters = List.of(
                new ResourceFilterDTO(TEXT, GREATER_THAN_OR_EQUAL, "dummyValue", "dummyColumn")
        );
        assertThrows(IllegalArgumentException.class, () -> builder.buildSpecification(resultUuid, textResourceFilters));

        List<ResourceFilterDTO> numResourceFilters = List.of(
                new ResourceFilterDTO(NUMBER, IN, 1, "dummyColumn")
        );
        assertThrows(IllegalArgumentException.class, () -> builder.buildSpecification(resultUuid, numResourceFilters));

        List<ResourceFilterDTO> booleanResourceFilters = List.of(
                new ResourceFilterDTO(BOOLEAN, CONTAINS, true, "dummyColumn")
        );
        assertThrows(IllegalArgumentException.class, () -> builder.buildSpecification(resultUuid, booleanResourceFilters));
    }

    // test specific dummy implementation
    private static final class CommonSpecificationBuilderTestImpl extends AbstractCommonSpecificationBuilder<Object> {

        @Override
        public boolean isNotParentFilter(ResourceFilterDTO filter) {
            return !filter.column().equals("parent.dummyNumberColumn");
        }

        @Override
        public String getIdFieldName() {
            return "id";
        }

        @Override
        public Path<UUID> getResultIdPath(Root<Object> root) {
            return root.get("resultId");
        }

        @Override
        public Specification<Object> addSpecificFilterWhenNoChildrenFilter() {
            return SpecificationUtils.isNotEmpty("dummyColumn");
        }

        @Override
        public Specification<Object> addSpecificFilterWhenChildrenFilters() {
            return addSpecificFilterWhenNoChildrenFilter();
        }
    }
}
