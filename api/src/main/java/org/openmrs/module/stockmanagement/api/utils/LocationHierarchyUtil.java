/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.utils;

import org.openmrs.Location;
import org.openmrs.api.context.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the location hierarchy from core's {@link Location} parent and child links.
 * <p>
 * Both lookups include the starting location itself and include retired locations; callers that
 * need to exclude retired locations filter afterwards.
 * <p>
 * These are candidates for core's LocationService: they are not stock specific and core offers no
 * "location plus its descendants/ancestors as ids" call.
 */
public final class LocationHierarchyUtil {
	
	private LocationHierarchyUtil() {
	}
	
	/**
	 * @param locationId the location to start from
	 * @return {@code locationId} followed by the ids of all of its descendants. If no location has that
	 *         id, the list holds only {@code locationId}.
	 */
	public static List<Integer> getSelfAndDescendantIds(Integer locationId) {
		Location location = Context.getLocationService().getLocation(locationId);
		if (location == null) {
			List<Integer> ids = new ArrayList<>();
			ids.add(locationId);
			return ids;
		}
		return getSelfAndDescendantIds(location);
	}
	
	/**
	 * @param location the location to start from
	 * @return the location's id followed by the ids of all of its descendants
	 */
	public static List<Integer> getSelfAndDescendantIds(Location location) {
		List<Integer> ids = new ArrayList<>();
		ids.add(location.getLocationId());
		for (Location descendant : Context.getLocationService().getDescendantLocations(location, true)) {
			ids.add(descendant.getLocationId());
		}
		return ids;
	}
	
	/**
	 * @param location the location to start from
	 * @return the location's id followed by its parent's, its grandparent's, and so on up to the root
	 */
	public static List<Integer> getSelfAndAncestorIds(Location location) {
		List<Integer> ids = new ArrayList<>();
		for (Location current = location; current != null; current = current.getParentLocation()) {
			ids.add(current.getLocationId());
		}
		return ids;
	}
}
