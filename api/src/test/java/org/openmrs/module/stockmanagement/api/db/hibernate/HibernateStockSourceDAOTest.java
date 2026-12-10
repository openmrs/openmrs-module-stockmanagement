/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.db.hibernate;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class HibernateStockSourceDAOTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private StockSourceDAO dao;
	
	private Concept donor;
	
	@BeforeEach
	public void setup() {
		Concept supplier = Context.getConceptService().getConcept(3);
		donor = Context.getConceptService().getConcept(5089);
		
		save("Medical Stores", "NMS", supplier, false);
		save("alpha Pharmacy", "AP", donor, false);
		save("Closed Depot", "MED", supplier, true);
	}
	
	@Test
	public void getStockSources_shouldMatchTheStartOfTheNameOrAcronymIgnoringCase() {
		assertEquals(Collections.singletonList("Medical Stores"), namesFor(StockSourceSearch.builder().query("med")));
		assertEquals(Collections.singletonList("Medical Stores"), namesFor(StockSourceSearch.builder().query("nm")));
		assertEquals(Collections.emptyList(), namesFor(StockSourceSearch.builder().query("Stores")));
	}
	
	@Test
	public void getStockSources_shouldNotTreatWildcardCharactersAsWildcards() {
		assertEquals(Collections.emptyList(), namesFor(StockSourceSearch.builder().query("%Stores")));
		assertEquals(Collections.emptyList(), namesFor(StockSourceSearch.builder().query("%")));
		assertEquals(Collections.emptyList(), namesFor(StockSourceSearch.builder().query("M_dical")));
	}
	
	@Test
	public void getStockSources_shouldFilterBySourceType() {
		assertEquals(Collections.singletonList("alpha Pharmacy"), namesFor(StockSourceSearch.builder().sourceType(donor)));
	}
	
	@Test
	public void getStockSources_shouldReturnVoidedStockSourcesOnlyWhenAsked() {
		assertEquals(Collections.singletonList("Closed Depot"),
		    namesFor(StockSourceSearch.builder().query("closed").includeVoided(true)));
		assertEquals(Collections.emptyList(), namesFor(StockSourceSearch.builder().query("closed")));
	}
	
	@Test
	public void getStockSources_shouldOrderByNameIgnoringCase() {
		assertEquals(Arrays.asList("alpha Pharmacy", "Closed Depot", "Medical Stores"),
		    namesFor(StockSourceSearch.builder().includeVoided(true)));
	}
	
	private List<String> namesFor(StockSourceSearch.StockSourceSearchBuilder search) {
		return dao.getStockSources(search.build()).stream().map(StockSource::getName).collect(Collectors.toList());
	}
	
	private void save(String name, String acronym, Concept sourceType, boolean voided) {
		StockSource stockSource = new StockSource();
		stockSource.setName(name);
		stockSource.setAcronym(acronym);
		stockSource.setSourceType(sourceType);
		stockSource.setVoided(voided);
		dao.saveStockSource(stockSource);
	}
}
