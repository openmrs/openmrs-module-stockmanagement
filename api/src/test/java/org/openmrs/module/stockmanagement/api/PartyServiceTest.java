/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.LocationTag;
import org.openmrs.api.LocationService;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class PartyServiceTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private StockSourceService stockSourceService;
	
	@Test
	public void nullAndBlankLookups_shouldReturnNullOrEmpty() {
		assertNull(partyService.getParty(null));
		assertNull(partyService.getPartyByUuid(null));
		assertNull(partyService.getPartyByUuid("  "));
		assertNull(partyService.getPartyByLocation(null));
		assertNull(partyService.getPartyByLocation(new Location()));
		assertNull(partyService.getOrCreatePartyByLocation(null));
		assertNull(partyService.getOrCreatePartyByLocation(new Location()));
		assertNull(partyService.getPartyByStockSource(null));
		assertNull(partyService.getPartyByStockSource(new StockSource()));
		assertTrue(partyService.getLocationParties(null).isEmpty());
		assertTrue(partyService.getLocationParties(new Location()).isEmpty());
		assertTrue(partyService.getDispensingLocationParties(null).isEmpty());
		assertTrue(partyService.getDispensingLocationParties(new Location()).isEmpty());
		assertTrue(partyService.getPartiesByLocationTags(Collections.emptyList()).isEmpty());
	}
	
	@Test
	public void saveParty_shouldValidateAndPersistAndVoidParty() {
		Party invalid = new Party();
		assertThrows(ValidationException.class, () -> partyService.saveParty(invalid));
		
		Location location = saveNewLocation("Saved Party Location " + UUID.randomUUID(), null);
		Party party = new Party();
		party.setLocation(location);
		Party saved = partyService.saveParty(party);
		assertNotNull(saved.getId());
		assertEquals(saved.getId(), partyService.getParty(saved.getId()).getId());
		assertEquals(saved.getId(), partyService.getPartyByUuid(saved.getUuid()).getId());
		
		Party voided = partyService.voidParty(saved, "Decommissioned");
		assertTrue(voided.getVoided());
		assertEquals("Decommissioned", voided.getVoidReason());
		assertNotNull(voided.getVoidedBy());
		assertNotNull(voided.getDateVoided());
		assertTrue(partyService.getParties(PartySearch.builder().partyIds(Collections.singletonList(saved.getId())).build())
		        .isEmpty());
		assertEquals(1,
		    partyService
		            .getParties(
		                PartySearch.builder().partyIds(Collections.singletonList(saved.getId())).includeVoided(true).build())
		            .size());
	}
	
	@Test
	public void getOrCreatePartyByLocation_shouldCreateThePartyOfALocationOnlyOnce() {
		Location location = saveNewLocation("OnDemand Location " + UUID.randomUUID(), null);
		assertNull(partyService.getPartyByLocation(location));
		
		Party created = partyService.getOrCreatePartyByLocation(location);
		
		assertNotNull(created.getId());
		assertEquals(location, created.getLocation());
		assertEquals(created.getId(), partyService.getOrCreatePartyByLocation(location).getId());
	}
	
	@Test
	public void getAllParties_shouldCreatePartiesForLocationsWithoutOneAndExcludeVoided() {
		Location newLocation = saveNewLocation("NoParty Yet " + UUID.randomUUID(), null);
		Location voidedLocation = saveNewLocation("Voided Party Location " + UUID.randomUUID(), null);
		Party voidedParty = partyService.getOrCreatePartyByLocation(voidedLocation);
		partyService.voidParty(voidedParty, "Retired party");
		Context.flushSession();
		Context.clearSession();
		
		List<Party> allParties = partyService.getAllParties();
		
		assertEquals(1, allParties.stream().filter(p -> newLocation.equals(p.getLocation())).count());
		assertNotNull(partyService.getPartyByLocation(newLocation));
		assertFalse(allParties.stream().anyMatch(p -> p.getId().equals(voidedParty.getId())));
	}
	
	@Test
	public void getLocationParties_shouldListTheLocationAndEveryLocationBelowIt() {
		Location parent = saveNewLocation("Parent " + UUID.randomUUID(), null);
		Location child = saveNewLocation("Child " + UUID.randomUUID(), parent);
		Location grandchild = saveNewLocation("Grandchild " + UUID.randomUUID(), child);
		Location outside = saveNewLocation("Outside " + UUID.randomUUID(), null);
		
		Party parentParty = partyService.getOrCreatePartyByLocation(parent);
		Party childParty = partyService.getOrCreatePartyByLocation(child);
		Party grandchildParty = partyService.getOrCreatePartyByLocation(grandchild);
		Party outsideParty = partyService.getOrCreatePartyByLocation(outside);
		Context.flushSession();
		Context.clearSession();
		
		List<Integer> partyIds = partyService.getLocationParties(parent).stream().map(Party::getId)
		        .collect(Collectors.toList());
		assertEquals(3, partyIds.size());
		assertTrue(partyIds.containsAll(Arrays.asList(parentParty.getId(), childParty.getId(), grandchildParty.getId())));
		assertFalse(partyIds.contains(outsideParty.getId()));
	}
	
	@Test
	public void locationTagQueries_shouldFilterByMainStoreMainPharmacyDispensaryAndHierarchy() {
		LocationTag mainStoreTag = ensureTag(StockLocationTags.MAIN_STORE_LOCATION_TAG);
		LocationTag mainPharmacyTag = ensureTag(StockLocationTags.MAIN_PHARMACY_LOCATION_TAG);
		LocationTag dispensaryTag = ensureTag(StockLocationTags.DISPENSARY_LOCATION_TAG);
		
		Location parent = saveNewLocation("Hospital", null, mainStoreTag);
		Location childPharmacy = saveNewLocation("Central Pharmacy", parent, mainPharmacyTag);
		Location grandchildDispensary = saveNewLocation("OPD Dispensary", childPharmacy, dispensaryTag);
		Location retiredDispensary = saveNewLocation("Old Dispensary", parent, dispensaryTag);
		retiredDispensary.setRetired(true);
		retiredDispensary.setRetireReason("Closed");
		retiredDispensary.setRetiredBy(Context.getAuthenticatedUser());
		retiredDispensary.setDateRetired(new Date());
		Context.getLocationService().saveLocation(retiredDispensary);
		Location externalDispensary = saveNewLocation("Remote Dispensary", null, dispensaryTag);
		
		StockSource vendor = new StockSource();
		vendor.setName("Vendor Source");
		vendor.setAcronym("VS");
		vendor.setSourceType(Context.getConceptService().getConcept(3));
		stockSourceService.saveStockSource(vendor);
		
		Party mainStoreParty = partyService.getOrCreatePartyByLocation(parent);
		Party mainPharmacyParty = partyService.getOrCreatePartyByLocation(childPharmacy);
		Party opdDispensaryParty = partyService.getOrCreatePartyByLocation(grandchildDispensary);
		Party retiredParty = partyService.getOrCreatePartyByLocation(retiredDispensary);
		Party externalDispensaryParty = partyService.getOrCreatePartyByLocation(externalDispensary);
		Party vendorParty = partyService.getPartyByStockSource(vendor);
		assertNotNull(vendorParty);
		Context.flushSession();
		Context.clearSession();
		
		List<Integer> stockHoldingIds = partyService.getStockHoldingParties().stream().map(Party::getId)
		        .collect(Collectors.toList());
		assertTrue(stockHoldingIds.containsAll(Arrays.asList(mainStoreParty.getId(), mainPharmacyParty.getId(),
		    opdDispensaryParty.getId(), externalDispensaryParty.getId())));
		assertFalse(stockHoldingIds.contains(retiredParty.getId()));
		assertFalse(stockHoldingIds.contains(vendorParty.getId()));
		
		List<Integer> dispensingIds = partyService.getDispensingLocationParties(parent).stream().map(Party::getId)
		        .collect(Collectors.toList());
		assertEquals(2, dispensingIds.size());
		assertTrue(dispensingIds.containsAll(Arrays.asList(mainPharmacyParty.getId(), opdDispensaryParty.getId())));
		assertFalse(dispensingIds.contains(mainStoreParty.getId()));
		assertFalse(dispensingIds.contains(retiredParty.getId()));
		assertFalse(dispensingIds.contains(externalDispensaryParty.getId()));
		
		List<Integer> mainPharmacyIds = partyService.getMainPharmacyParties().stream().map(Party::getId)
		        .collect(Collectors.toList());
		assertTrue(mainPharmacyIds.contains(mainPharmacyParty.getId()));
		assertFalse(mainPharmacyIds.contains(mainStoreParty.getId()));
		assertFalse(mainPharmacyIds.contains(opdDispensaryParty.getId()));
		
		List<Integer> customTagIds = partyService.getPartiesByLocationTags(Collections.singletonList("  main store  "))
		        .stream().map(Party::getId).collect(Collectors.toList());
		assertTrue(customTagIds.contains(mainStoreParty.getId()));
		assertFalse(customTagIds.contains(mainPharmacyParty.getId()));
	}
	
	private LocationTag ensureTag(String name) {
		LocationService locationService = Context.getLocationService();
		LocationTag tag = locationService.getLocationTagByName(name);
		if (tag == null) {
			tag = locationService.saveLocationTag(new LocationTag(name, name));
		}
		return tag;
	}
	
	private Location saveNewLocation(String name, Location parent, LocationTag... tags) {
		Location location = new Location();
		location.setName(name);
		location.setParentLocation(parent);
		for (LocationTag tag : tags) {
			location.addTag(tag);
		}
		return Context.getLocationService().saveLocation(location);
	}
}
