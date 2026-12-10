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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.Location;
import org.openmrs.LocationTag;
import org.openmrs.api.LocationService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class HibernatePartyDAOTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private PartyDAO dao;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	@Test
	public void saveParty_shouldSaveAndLoadAllProperties() {
		Location location = createLocation("Main Clinic " + UUID.randomUUID(), false);
		StockSource stockSource = createStockSource("Vendor " + UUID.randomUUID(), "VND", false);
		
		Date now = new Date((System.currentTimeMillis() / 1000) * 1000);
		Party party = new Party();
		party.setCreator(Context.getAuthenticatedUser());
		party.setDateCreated(now);
		party.setChangedBy(Context.getAuthenticatedUser());
		party.setDateChanged(now);
		party.setVoided(true);
		party.setDateVoided(now);
		party.setVoidedBy(Context.getAuthenticatedUser());
		party.setVoidReason("Obsolete party");
		party.setLocation(location);
		party.setStockSource(stockSource);
		
		dao.saveParty(party);
		Context.flushSession();
		Context.clearSession();
		
		Party saved = dao.getPartyByUuid(party.getUuid());
		assertNotNull(saved);
		assertEquals(saved.getId(), dao.getParty(saved.getId()).getId());
		assertThat(saved, hasProperty("uuid", is(party.getUuid())));
		assertThat(saved, hasProperty("creator", is(party.getCreator())));
		assertEquals(now.getTime(), saved.getDateCreated().getTime());
		assertThat(saved, hasProperty("changedBy", is(party.getChangedBy())));
		assertEquals(now.getTime(), saved.getDateChanged().getTime());
		assertThat(saved, hasProperty("voided", is(true)));
		assertEquals(now.getTime(), saved.getDateVoided().getTime());
		assertThat(saved, hasProperty("voidedBy", is(party.getVoidedBy())));
		assertThat(saved, hasProperty("voidReason", is("Obsolete party")));
		assertThat(saved, hasProperty("location", is(location)));
		assertThat(saved, hasProperty("stockSource", is(stockSource)));
	}
	
	@Test
	public void getPartyByLocationAndStockSource_shouldReturnMatchingParties() {
		Location location = createLocation("Ward A", false);
		StockSource stockSource = createStockSource("External Supplier", "EXT", false);
		Party locationParty = createLocationParty(location, false);
		Party sourceParty = createStockSourceParty(stockSource, false);
		Context.flushSession();
		Context.clearSession();
		
		assertEquals(locationParty.getId(), dao.getPartyByLocation(location).getId());
		assertEquals(sourceParty.getId(), dao.getPartyByStockSource(stockSource).getId());
	}
	
	@Test
	public void deleteParty_shouldRemovePartyFromDatabaseAndSession() {
		Location location = createLocation("Temporary Store", false);
		Party party = createLocationParty(location, false);
		Context.flushSession();
		Integer partyId = party.getId();
		
		dao.deleteParty(party);
		Context.flushSession();
		
		assertNull(dao.getParty(partyId));
		assertNull(dao.getPartyByLocation(location));
	}
	
	@Test
	public void getParties_shouldSearchByTextIgnoringCaseAndEscapingWildcards() {
		Party alpha = createLocationParty(createLocation("alpha Pharmacy", false), false);
		Party beta = createStockSourceParty(createStockSource("Medical_Stores%100!Test", "MST", false), false);
		Party closed = createLocationParty(createLocation("Closed Depot", false), true);
		Context.flushSession();
		
		assertEquals(Collections.singletonList(alpha.getId()), idsFor(PartySearch.builder().query("PHARMACY").build()));
		assertEquals(Collections.singletonList(beta.getId()), idsFor(PartySearch.builder().query("stores%100!").build()));
		assertEquals(Collections.emptyList(), idsFor(PartySearch.builder().query("MedicalXStores").build()));
		assertEquals(Collections.emptyList(), idsFor(PartySearch.builder().query("Closed").build()));
		assertEquals(Collections.singletonList(closed.getId()),
		    idsFor(PartySearch.builder().query("closed").includeVoided(true).build()));
	}
	
	@Test
	public void getParties_shouldFilterByIdsUuidsAndEntityTypeFlags() {
		Location loc1 = createLocation("Loc One", false);
		Location loc2 = createLocation("Loc Two", true);
		StockSource ss = createStockSource("Supplier Two", "ST2", false);
		Party p1 = createLocationParty(loc1, false);
		Party p2 = createLocationParty(loc2, false);
		Party p3 = createStockSourceParty(ss, false);
		Context.flushSession();
		
		assertEquals(Collections.singletonList(p1.getId()),
		    idsFor(PartySearch.builder().partyIds(Collections.singletonList(p1.getId())).build()));
		assertEquals(Collections.singletonList(p3.getId()),
		    idsFor(PartySearch.builder().partyUuids(Collections.singletonList(p3.getUuid())).build()));
		assertEquals(Arrays.asList(p1.getId(), p2.getId()),
		    idsFor(PartySearch.builder().locationIds(Arrays.asList(loc1.getLocationId(), loc2.getLocationId())).build()));
		assertEquals(Collections.singletonList(p1.getId()),
		    idsFor(PartySearch.builder().locationUuids(Collections.singletonList(loc1.getUuid())).build()));
		assertEquals(Arrays.asList(p1.getId(), p3.getId()),
		    idsFor(PartySearch.builder().excludeRetiredLocations(true).build()));
		assertEquals(Arrays.asList(p1.getId(), p2.getId()),
		    idsFor(PartySearch.builder().hasLocation(true).hasStockSource(false).build()));
		assertEquals(Collections.singletonList(p3.getId()),
		    idsFor(PartySearch.builder().hasLocation(false).hasStockSource(true).build()));
		assertEquals(Collections.emptyList(), idsFor(PartySearch.builder().locationIds(Collections.emptyList()).build()));
		assertEquals(0L, dao.getPartyCount(PartySearch.builder().locationIds(Collections.emptyList()).build()));
	}
	
	@Test
	public void getParties_shouldFilterByNonRetiredLocationTagsIgnoringCaseAndDeduplicate() {
		LocationTag mainStoreTag = ensureTag(StockLocationTags.MAIN_STORE_LOCATION_TAG, false);
		LocationTag dispensaryTag = ensureTag(StockLocationTags.DISPENSARY_LOCATION_TAG, false);
		LocationTag retiredTag = ensureTag("Retired Tag " + UUID.randomUUID().toString().substring(0, 8), true);
		
		Location activeTagged = createLocation("Store Multi Tag", false, mainStoreTag, dispensaryTag);
		Location retiredLocationTagged = createLocation("Retired Store Tag", true, mainStoreTag);
		Location onlyRetiredTag = createLocation("Only Retired Tag", false, retiredTag);
		
		Party pActive = createLocationParty(activeTagged, false);
		Party pRetiredLoc = createLocationParty(retiredLocationTagged, false);
		createLocationParty(onlyRetiredTag, false);
		Context.flushSession();
		
		List<Integer> matched = idsFor(
		    PartySearch.builder().locationTags(Arrays.asList(" main store ", "DISPENSARY", retiredTag.getName()))
		            .excludeRetiredLocations(true).build());
		assertEquals(Collections.singletonList(pActive.getId()), matched);
		
		List<Integer> includingRetiredLocs = idsFor(
		    PartySearch.builder().locationTags(Collections.singletonList("MAIN STORE")).build());
		assertEquals(Arrays.asList(pRetiredLoc.getId(), pActive.getId()), includingRetiredLocs);
		assertEquals(0L, dao.getPartyCount(PartySearch.builder().locationTags(Collections.singletonList("   ")).build()));
	}
	
	@Test
	public void getPartiesAndCount_shouldOrderAlphabeticallyAndPaginate() {
		Party charlie = createLocationParty(createLocation("Charlie Store", false), false);
		Party alpha = createLocationParty(createLocation("alpha Clinic", false), false);
		Party bravo = createStockSourceParty(createStockSource("Bravo Depot", "BD", false), false);
		Context.flushSession();
		
		PartySearch search = PartySearch.builder().partyIds(Arrays.asList(charlie.getId(), alpha.getId(), bravo.getId()))
		        .build();
		assertEquals(3L, dao.getPartyCount(search));
		assertEquals(Arrays.asList(alpha.getId(), bravo.getId(), charlie.getId()), idsFor(search));
		
		PartySearch page = PartySearch.builder().partyIds(Arrays.asList(charlie.getId(), alpha.getId(), bravo.getId()))
		        .startIndex(1).limit(1).build();
		assertEquals(Collections.singletonList(bravo.getId()), idsFor(page));
		assertEquals(Collections.emptyList(), dao.getParties(PartySearch.builder().limit(0).build()));
	}
	
	@Test
	public void bulkHelpers_shouldLoadTagsMissingLocationsIdsAndNames() {
		LocationTag tag = ensureTag(StockLocationTags.MAIN_PHARMACY_LOCATION_TAG, false);
		Location locWithParty = createLocation("Location With Party", false, tag);
		Location locWithoutParty = createLocation("Location Without Party", false);
		StockSource source = createStockSource("Named Supplier", "NS", false);
		
		Party p1 = createLocationParty(locWithParty, false);
		Party p2 = createStockSourceParty(source, false);
		Context.flushSession();
		Context.clearSession();
		
		List<Party> allWithTags = dao.getAllPartiesWithLocationTags();
		Party loaded = allWithTags.stream().filter(p -> p.getId().equals(p1.getId())).findFirst().orElse(null);
		assertNotNull(loaded);
		assertTrue(Hibernate.isInitialized(loaded.getLocation().getTags()));
		assertEquals(1, loaded.getLocation().getTags().size());
		
		List<Location> withoutParty = dao.getLocationsWithoutParty();
		assertTrue(withoutParty.stream().anyMatch(l -> l.getLocationId().equals(locWithoutParty.getLocationId())));
		assertFalse(withoutParty.stream().anyMatch(l -> l.getLocationId().equals(locWithParty.getLocationId())));
		
		Map<Integer, Integer> locPartyIds = dao
		        .getLocationPartyIds(Arrays.asList(locWithParty.getLocationId(), locWithoutParty.getLocationId()));
		assertEquals(Collections.singletonMap(locWithParty.getLocationId(), p1.getId()), locPartyIds);
		assertTrue(dao.getLocationPartyIds(Collections.emptyList()).isEmpty());
		
		Map<String, Integer> partyIds = dao.getPartyIds(Arrays.asList(p1.getUuid(), p2.getUuid()));
		assertEquals(p1.getId(), partyIds.get(p1.getUuid()));
		assertEquals(p2.getId(), partyIds.get(p2.getUuid()));
		assertTrue(dao.getPartyIds(Collections.emptyList()).isEmpty());
		
		Map<Integer, String> names = dao.getPartyNames(Arrays.asList(p1.getId(), p2.getId()));
		assertEquals("Location With Party", names.get(p1.getId()));
		assertEquals("Named Supplier", names.get(p2.getId()));
		assertTrue(dao.getPartyNames(Collections.emptyList()).isEmpty());
	}
	
	private List<Integer> idsFor(PartySearch search) {
		return dao.getParties(search).stream().map(Party::getId).collect(Collectors.toList());
	}
	
	private LocationTag ensureTag(String name, boolean retired) {
		LocationService locationService = Context.getLocationService();
		LocationTag tag = locationService.getLocationTagByName(name);
		if (tag == null) {
			tag = new LocationTag(name, name);
			tag.setRetired(retired);
			if (retired) {
				tag.setRetireReason("Test retired tag");
				tag.setRetiredBy(Context.getAuthenticatedUser());
				tag.setDateRetired(new Date());
			}
			tag = locationService.saveLocationTag(tag);
		}
		return tag;
	}
	
	private Location createLocation(String name, boolean retired, LocationTag... tags) {
		Location location = new Location();
		location.setName(name);
		location.setRetired(retired);
		if (retired) {
			location.setRetireReason("Retired in test");
			location.setRetiredBy(Context.getAuthenticatedUser());
			location.setDateRetired(new Date());
		}
		for (LocationTag tag : tags) {
			location.addTag(tag);
		}
		return Context.getLocationService().saveLocation(location);
	}
	
	private StockSource createStockSource(String name, String acronym, boolean voided) {
		Concept sourceType = Context.getConceptService().getConcept(3);
		StockSource stockSource = new StockSource();
		stockSource.setName(name);
		stockSource.setAcronym(acronym);
		stockSource.setSourceType(sourceType);
		stockSource.setVoided(voided);
		return stockSourceDAO.saveStockSource(stockSource);
	}
	
	private Party createLocationParty(Location location, boolean voided) {
		Party party = new Party();
		party.setLocation(location);
		party.setCreator(Context.getAuthenticatedUser());
		party.setDateCreated(new Date());
		party.setVoided(voided);
		return dao.saveParty(party);
	}
	
	private Party createStockSourceParty(StockSource stockSource, boolean voided) {
		Party party = new Party();
		party.setStockSource(stockSource);
		party.setCreator(Context.getAuthenticatedUser());
		party.setDateCreated(new Date());
		party.setVoided(voided);
		return dao.saveParty(party);
	}
}
