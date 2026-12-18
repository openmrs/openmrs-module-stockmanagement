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

import java.util.ArrayList;
import java.util.List;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.openmrs.Location;
import org.openmrs.api.impl.BaseOpenmrsService;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@RequiredArgsConstructor
public class PartyServiceImpl extends BaseOpenmrsService implements PartyService {
	
	private final PartyDAO dao;
	
	@Override
	@Transactional(readOnly = true)
	public Party getParty(@NonNull Integer id) {
		return dao.getParty(id);
	}
	
	@Override
	@Transactional(readOnly = true)
	public Party getPartyByUuid(@NonNull String uuid) {
		return dao.getPartyByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public Party getPartyByLocation(@NonNull Location location) {
		return dao.getPartyByLocation(location);
	}
	
	@Override
	@Transactional(readOnly = true)
	public Party getPartyByStockSource(@NonNull StockSource stockSource) {
		return dao.getPartyByStockSource(stockSource);
	}
	
	@Override
	public List<Party> getAllParties() {
		for (Location location : dao.getLocationsWithoutParty()) {
			Party party = new Party();
			party.setLocation(location);
			dao.saveParty(party);
		}
		return dao.getAllParties();
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Party> getPartiesByLocationAndDescendants(@NonNull Location location) {
		List<Location> locations = new ArrayList<>();
		locations.add(location);
		locations.addAll(location.getDescendantLocations(true));
		return dao.getPartiesByLocations(locations);
	}
	
	@Override
	public Party getOrCreateParty(@NonNull Location location) {
		Party party = dao.getPartyByLocation(location);
		if (party == null) {
			party = new Party();
			party.setLocation(location);
			dao.saveParty(party);
		}
		return party;
	}
	
	@Override
	public Party getOrCreateParty(@NonNull StockSource stockSource) {
		Party party = dao.getPartyByStockSource(stockSource);
		if (party == null) {
			party = new Party();
			party.setStockSource(stockSource);
			dao.saveParty(party);
		}
		return party;
	}
}
