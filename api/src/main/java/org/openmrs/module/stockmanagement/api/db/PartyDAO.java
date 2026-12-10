/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.db;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import lombok.NonNull;
import org.openmrs.Location;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;

public interface PartyDAO {
	
	/**
	 * @return the party, or null when there is none with this id
	 */
	Party getParty(@NonNull Integer id);
	
	/**
	 * @return the party, or null when there is none with this uuid
	 */
	Party getPartyByUuid(@NonNull String uuid);
	
	/**
	 * @return the party for this location, or null when there is none
	 */
	Party getPartyByLocation(@NonNull Location location);
	
	/**
	 * @return the party for this stock source, or null when there is none
	 */
	Party getPartyByStockSource(@NonNull StockSource stockSource);
	
	/**
	 * @return the matching parties ordered by name
	 */
	List<Party> getParties(@NonNull PartySearch search);
	
	/**
	 * @return the total number of parties matching the search criteria
	 */
	long getPartyCount(@NonNull PartySearch search);
	
	/**
	 * @return all non-voided parties ordered by name, with location tags initialized
	 */
	List<Party> getAllPartiesWithLocationTags();
	
	Party saveParty(@NonNull Party party);
	
	void deleteParty(@NonNull Party party);
	
	/**
	 * @return all OpenMRS locations that do not yet have a corresponding party record
	 */
	Location getLocation(@NonNull Integer locationId);
	
	List<Location> getLocationsWithoutParty();
	
	/**
	 * @return a map of locationId to partyId for the given locationIds
	 */
	Map<Integer, Integer> getLocationPartyIds(@NonNull Collection<Integer> locationIds);
	
	/**
	 * @return a map of partyUuid to partyId for the given party uuids
	 */
	Map<String, Integer> getPartyIds(@NonNull Collection<String> uuids);
	
	/**
	 * @return a map of partyId to display name (location name or stock source name)
	 */
	Map<Integer, String> getPartyNames(@NonNull Collection<Integer> partyIds);
}
