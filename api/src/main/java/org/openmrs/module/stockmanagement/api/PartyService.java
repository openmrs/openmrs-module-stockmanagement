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

import java.util.Collection;
import java.util.List;

import lombok.NonNull;
import org.openmrs.Location;
import org.openmrs.annotation.Authorized;
import org.openmrs.api.OpenmrsService;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;

/**
 * Manages stock parties, the OpenMRS locations and stock sources that stock is held at, received
 * from, or issued to.
 */
public interface PartyService extends OpenmrsService {
	
	/**
	 * @return the party, or null when the id is null or matches none
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_PARTY_READ)
	Party getParty(Integer id);
	
	/**
	 * @return the party, or null when the uuid is null, blank, or matches none
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_RECEIVEITEMS, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE,
	        Privileges.APP_STOCKMANAGEMENT_REPORTS, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	Party getPartyByUuid(String uuid);
	
	/**
	 * @return the party of the location, or null when the location is null or has no party yet
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.APP_STOCKMANAGEMENT_STOCKITEMS, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	Party getPartyByLocation(Location location);
	
	/**
	 * Gets the party of a location, creating it the first time the location is used for stock. Use this
	 * where stock is about to be recorded or reported at the location, and
	 * {@link #getPartyByLocation(Location)} where a missing party only means there is nothing to find.
	 * <p>
	 * The database allows one party per location, so when two requests create the party of the same
	 * location at the same moment, one of them fails and succeeds when it is sent again.
	 *
	 * @param location the location to get the party of
	 * @return the party, or null when the location is null
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE,
	        Privileges.APP_STOCKMANAGEMENT_REPORTS, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	Party getOrCreatePartyByLocation(Location location);
	
	/**
	 * @return the party of the stock source, or null when the stock source is null or has none
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE,
	        Privileges.APP_STOCKMANAGEMENT_REPORTS, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	Party getPartyByStockSource(StockSource stockSource);
	
	/**
	 * @return the matching parties ordered by name
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	List<Party> getParties(@NonNull PartySearch search);
	
	/**
	 * @return the total number of parties matching the search criteria
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	long getPartyCount(@NonNull PartySearch search);
	
	/**
	 * Lists every non-voided party. A location that has no party yet gets one first, so that a location
	 * added while the server is running can be picked for stock straight away.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_PARTY_READ)
	List<Party> getAllParties();
	
	/**
	 * @return non-voided parties at the given location and all of its descendant locations
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	List<Party> getLocationParties(Location atLocation);
	
	/**
	 * @return non-voided parties at non-retired locations carrying any of the given location tag names
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE,
	        Privileges.APP_STOCKMANAGEMENT_REPORTS, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	List<Party> getPartiesByLocationTags(@NonNull Collection<String> locationTags);
	
	/**
	 * @return non-voided parties at non-retired stock-holding locations (Main Pharmacy, Dispensary, or
	 *         Main Store)
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	List<Party> getStockHoldingParties();
	
	/**
	 * @return non-voided parties at non-retired dispensing locations (Main Pharmacy or Dispensary) at
	 *         or below the given location
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE,
	        Privileges.APP_STOCKMANAGEMENT_REPORTS, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	List<Party> getDispensingLocationParties(Location atLocation);
	
	/**
	 * @return non-voided parties at non-retired Main Pharmacy locations
	 */
	@Authorized(value = { Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE,
	        Privileges.APP_STOCKMANAGEMENT_REPORTS, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	List<Party> getMainPharmacyParties();
	
	/**
	 * Saves a party.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE)
	Party saveParty(@NonNull Party party);
	
	/**
	 * Voids a party.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE)
	Party voidParty(@NonNull Party party, String reason);
}
