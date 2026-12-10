/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.impl;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.openmrs.Location;
import org.openmrs.api.context.Context;
import org.openmrs.api.impl.BaseOpenmrsService;
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.module.stockmanagement.api.utils.LocationHierarchyUtil;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@RequiredArgsConstructor
public class PartyServiceImpl extends BaseOpenmrsService implements PartyService {
	
	private final PartyDAO dao;
	
	@Override
	@Transactional(readOnly = true)
	public Party getParty(Integer id) {
		return id == null ? null : dao.getParty(id);
	}
	
	@Override
	@Transactional(readOnly = true)
	public Party getPartyByUuid(String uuid) {
		return StringUtils.isBlank(uuid) ? null : dao.getPartyByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public Party getPartyByLocation(Location location) {
		return location == null || location.getLocationId() == null ? null : dao.getPartyByLocation(location);
	}
	
	@Override
	public Party getOrCreatePartyByLocation(Location location) {
		if (location == null || location.getLocationId() == null) {
			return null;
		}
		Party party = dao.getPartyByLocation(location);
		return party != null ? party : createParty(location);
	}
	
	@Override
	@Transactional(readOnly = true)
	public Party getPartyByStockSource(StockSource stockSource) {
		return stockSource == null || stockSource.getId() == null ? null : dao.getPartyByStockSource(stockSource);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getParties(@NonNull PartySearch search) {
		return dao.getParties(search);
	}
	
	@Override
	@Transactional(readOnly = true)
	public long getPartyCount(@NonNull PartySearch search) {
		return dao.getPartyCount(search);
	}
	
	@Override
	public List<Party> getAllParties() {
		dao.getLocationsWithoutParty().forEach(this::createParty);
		return dao.getAllPartiesWithLocationTags();
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getLocationParties(Location atLocation) {
		if (atLocation == null || atLocation.getLocationId() == null) {
			return Collections.emptyList();
		}
		return dao.getParties(PartySearch.builder().locationIds(getSelfAndDescendantLocationIds(atLocation)).build());
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getPartiesByLocationTags(@NonNull Collection<String> locationTags) {
		if (locationTags.isEmpty()) {
			return Collections.emptyList();
		}
		return dao.getParties(PartySearch.builder().locationTags(locationTags).excludeRetiredLocations(true).build());
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getStockHoldingParties() {
		return getPartiesByLocationTags(Arrays.asList(StockLocationTags.MAIN_PHARMACY_LOCATION_TAG,
		    StockLocationTags.DISPENSARY_LOCATION_TAG, StockLocationTags.MAIN_STORE_LOCATION_TAG));
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getDispensingLocationParties(Location atLocation) {
		if (atLocation == null || atLocation.getLocationId() == null) {
			return Collections.emptyList();
		}
		return dao.getParties(PartySearch.builder().locationIds(getSelfAndDescendantLocationIds(atLocation))
		        .locationTags(
		            Arrays.asList(StockLocationTags.MAIN_PHARMACY_LOCATION_TAG, StockLocationTags.DISPENSARY_LOCATION_TAG))
		        .excludeRetiredLocations(true).build());
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getMainPharmacyParties() {
		return getPartiesByLocationTags(Collections.singletonList(StockLocationTags.MAIN_PHARMACY_LOCATION_TAG));
	}
	
	@Override
	public Party saveParty(@NonNull Party party) {
		return dao.saveParty(party);
	}
	
	@Override
	public Party voidParty(@NonNull Party party, String reason) {
		return Context.getService(PartyService.class).saveParty(party);
	}
	
	private List<Integer> getSelfAndDescendantLocationIds(Location atLocation) {
		Location managedLocation = dao.getLocation(atLocation.getLocationId());
		return managedLocation != null ? LocationHierarchyUtil.getSelfAndDescendantIds(managedLocation)
		        : Collections.singletonList(atLocation.getLocationId());
	}
	
	private Party createParty(Location location) {
		Party party = new Party();
		party.setLocation(location);
		party.setCreator(Context.getAuthenticatedUser());
		party.setDateCreated(new Date());
		return dao.saveParty(party);
	}
}
