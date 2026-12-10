/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.search;

import java.util.Collection;

import lombok.Builder;
import lombok.Data;

/**
 * What to look for when searching stock parties. A criterion that is left out is not applied.
 */
@Data
@Builder
public class PartySearch {
	
	/**
	 * Matches parties whose location name or stock source name contains this text, ignoring case.
	 */
	private String query;
	
	private Collection<Integer> partyIds;
	
	private Collection<String> partyUuids;
	
	private Collection<Integer> locationIds;
	
	private Collection<String> locationUuids;
	
	/**
	 * Matches location parties whose location carries any of these tag names, ignoring case.
	 */
	private Collection<String> locationTags;
	
	private Boolean hasLocation;
	
	private Boolean hasStockSource;
	
	private boolean includeVoided;
	
	private boolean excludeRetiredLocations;
	
	private Integer startIndex;
	
	private Integer limit;
}
