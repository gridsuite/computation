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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.gridsuite.computation.dto.ResourceFilterDTO.DataType.*;
import static org.gridsuite.computation.dto.ResourceFilterDTO.Type.*;
import static org.gridsuite.computation.utils.SpecificationUtils.ARRAY_VALUES_SEPARATOR;
import static org.gridsuite.computation.utils.SpecificationUtils.MAX_BIND_PARAMETERS;
import static org.gridsuite.computation.utils.SpecificationUtils.MAX_IN_CLAUSE_SIZE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommonSpecificationBuilderTest {

    UUID resUuid = UUID.randomUUID();
    CommonSpecificationBuilderTestImpl builder;
    CriteriaBuilder cb;
    Root<Object> root;
    Path<Object> path;
    Expression<String> exprString;
    Expression<Double> exprDouble;

    @BeforeEach
    void init() {
        builder = new CommonSpecificationBuilderTestImpl();
        cb = mock(CriteriaBuilder.class);
        root = mock(Root.class);
        path = mock(Path.class);
        exprString = mock(Expression.class);

        // Configure mocks' behavior
        when(root.get(anyString())).thenReturn(path);
        when(cb.equal(any(Path.class), any(UUID.class))).thenReturn(mock(Predicate.class));
        when(path.get(anyString())).thenReturn(path);
        when(path.as(String.class)).thenReturn(exprString);
        when(path.as(Double.class)).thenReturn(exprDouble);
        when(cb.upper(exprString)).thenReturn(exprString);
        when(exprString.as(String.class)).thenReturn(exprString);

        // stubs needed by the IN strategies (chunked OR and single array parameter)
        doReturn(mock(Predicate.class)).when(exprString).in(anyCollection());
        doReturn(mock(Predicate.class)).when(cb).or(any(Predicate[].class));
        doReturn(mock(Predicate.class)).when(cb).disjunction();
        doReturn(mock(Predicate.class)).when(cb).isNotNull(any(Expression.class));
        doReturn(mock(Predicate.class)).when(cb).not(any(Predicate.class));
        doReturn(exprString).when(cb).literal(anyString());
        doReturn(exprString).when(cb).function(anyString(), any(), any(Expression[].class));
        Predicate mockedPredicate = mock(Predicate.class);
        when(cb.and(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(mockedPredicate);
    }

    @Test
    void testResultUuidEquals() {
        when(root.get("resultId")).thenReturn(path);
        Predicate mockedPredicate = mock(Predicate.class);
        when(cb.equal(path, resUuid)).thenReturn(mockedPredicate);

        var specification = builder.resultUuidEquals(resUuid);
        assertNotNull(specification);
    }

    @Test
    void testBuildSpecification() {
        CriteriaQuery<?> cq = mock(CriteriaQuery.class);

        List<String> tooManyInValues = new ArrayList<>(
                List.of("dummyColumnValue", "otherDummyColumnValue", "willTriggerChunksSecurity")
        );
        for (int i = 0; i < MAX_IN_CLAUSE_SIZE + 1; ++i) {
            tooManyInValues.add("dummyValue" + i);
        }

        // test data
        List<ResourceFilterDTO> resourceFilters = List.of(
                new ResourceFilterDTO(TEXT, EQUALS, "dummyColumnValue", "dummyColumn"),
                new ResourceFilterDTO(TEXT, NOT_EQUAL, "dummyColumnValue", "dummyColumn"),
                new ResourceFilterDTO(TEXT, NOT_EQUAL, List.of("dummyColumnValue", "otherDummyColumnValue"), "dummyColumn"),
                new ResourceFilterDTO(TEXT, STARTS_WITH, "dum", "dummyColumn"),
                new ResourceFilterDTO(TEXT, IN, List.of("dummyColumnValue", "otherDummyColumnValue"), "dummyColumn"),
                new ResourceFilterDTO(TEXT, IN, tooManyInValues, "dummyColumn"),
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
    void testInFilterWithSmallListUsesOneSingleInClause() {
        List<String> values = buildValues(MAX_IN_CLAUSE_SIZE);

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, values, "dummyColumn")));

        // one single 'in (...)' holding all the values, no chunking and no array function
        ArgumentCaptor<Collection<String>> inValuesCaptor = ArgumentCaptor.captor();
        verify(exprString).in(inValuesCaptor.capture());
        assertEquals(toUpperCase(values), List.copyOf(inValuesCaptor.getValue()));
        verify(cb, never()).or(any(Predicate[].class));
        verify(cb, never()).function(anyString(), any(), any(Expression[].class));
    }

    @Test
    void testInFilterWithMediumListIsChunkedIntoAFlatOr() {
        // 2 chunks : enough to trigger the chunking, not enough to switch to the array strategy
        List<String> values = buildValues(MAX_IN_CLAUSE_SIZE + 1);

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, values, "dummyColumn")));

        ArgumentCaptor<Collection<String>> inValuesCaptor = ArgumentCaptor.captor();
        verify(exprString, times(2)).in(inValuesCaptor.capture());
        List<Collection<String>> chunks = inValuesCaptor.getAllValues();
        assertEquals(MAX_IN_CLAUSE_SIZE, chunks.get(0).size());
        assertEquals(1, chunks.get(1).size());
        assertEquals(values.size(), chunks.stream().mapToInt(Collection::size).sum());

        // the disjunction is flat : one single 'or' call holding every chunk, never a nested one
        ArgumentCaptor<Predicate[]> orCaptor = ArgumentCaptor.forClass(Predicate[].class);
        verify(cb).or(orCaptor.capture());
        assertEquals(2, orCaptor.getValue().length);
        verify(cb, never()).function(anyString(), any(), any(Expression[].class));
    }

    @Test
    void testInFilterWithHugeListUsesOneSingleBindParameter() {
        List<String> values = buildValues(MAX_BIND_PARAMETERS + 1);

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, values, "dummyColumn")));

        // no 'in (...)' at all : the 65535 bind parameters limit cannot be reached anymore
        verify(exprString, never()).in(anyCollection());
        verify(cb, never()).or(any(Predicate[].class));

        ArgumentCaptor<String> functionNameCaptor = ArgumentCaptor.captor();
        verify(cb, times(2)).function(functionNameCaptor.capture(), any(), any(Expression[].class));
        assertEquals(List.of("pg_catalog.string_to_array", "pg_catalog.array_position"), functionNameCaptor.getAllValues());
        verify(cb).isNotNull(any(Expression.class));

        // all the values are concatenated into one single literal, the second one being the separator
        ArgumentCaptor<String> literalCaptor = ArgumentCaptor.captor();
        verify(cb, times(2)).literal(literalCaptor.capture());
        assertEquals(String.join(ARRAY_VALUES_SEPARATOR, toUpperCase(values)), literalCaptor.getAllValues().get(0));
        assertEquals(ARRAY_VALUES_SEPARATOR, literalCaptor.getAllValues().get(1));
    }

    @Test
    void testNotEqualFilterWithHugeListNegatesTheArrayPredicate() {
        List<String> values = buildValues(MAX_BIND_PARAMETERS + 1);

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, NOT_EQUAL, values, "dummyColumn")));

        verify(cb).isNotNull(any(Expression.class));
        verify(cb).not(any(Predicate.class));
        verify(exprString, never()).in(anyCollection());
    }

    @Test
    void testInFilterFallsBackToChunksWhenAValueContainsTheSeparator() {
        List<String> values = new ArrayList<>(buildValues(MAX_BIND_PARAMETERS + 1));
        // a value containing the separator would corrupt the array rebuilt by the database
        values.set(0, "value" + ARRAY_VALUES_SEPARATOR + "withSeparator");

        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, values, "dummyColumn")));

        verify(cb, never()).function(anyString(), any(), any(Expression[].class));
        int expectedChunks = (int) Math.ceil((double) values.size() / MAX_IN_CLAUSE_SIZE);
        verify(exprString, times(expectedChunks)).in(anyCollection());
        verify(cb).or(any(Predicate[].class));
    }

    @Test
    void testInFilterWithEmptyList() {
        assertNotNull(toPredicate(new ResourceFilterDTO(TEXT, IN, List.of(), "dummyColumn")));

        verify(exprString, never()).in(anyCollection());
        verify(cb, never()).function(anyString(), any(), any(Expression[].class));
    }

    private Predicate toPredicate(ResourceFilterDTO filter) {
        CriteriaQuery<?> cq = mock(CriteriaQuery.class);
        Specification<Object> specification = builder.buildSpecification(resUuid, List.of(filter), false);
        assertNotNull(specification);
        return specification.toPredicate(root, cq, cb);
    }

    private static List<String> buildValues(int size) {
        List<String> values = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            values.add("value" + i);
        }
        return values;
    }

    private static List<String> toUpperCase(List<String> values) {
        return values.stream().map(String::toUpperCase).toList();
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
