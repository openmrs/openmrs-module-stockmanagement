/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.web.resource;

import io.swagger.models.Model;
import io.swagger.models.ModelImpl;
import io.swagger.models.properties.ArrayProperty;
import io.swagger.models.properties.StringProperty;
import org.openmrs.LocationTag;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.dto.PartyDTO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.RefRepresentation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.module.webservices.rest.web.response.ResponseException;

import java.util.Collections;
import java.util.stream.Collectors;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/party", supportedClass = PartyDTO.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*", "1.11.*", "1.12.*",
                "2.*" })
public class PartyResource extends ResourceBase<PartyDTO> {
	
	@Override
	public PartyDTO getByUniqueId(String uniqueId) {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	protected void delete(PartyDTO delegate, String reason, RequestContext context) throws ResponseException {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		return doGetAll(context);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		return toAlreadyPaged(getPartyService().getAllParties().stream().map(this::toPartyDTO).collect(Collectors.toList()),
		    context);
	}
	
	private PartyDTO toPartyDTO(Party party) {
		PartyDTO dto = new PartyDTO();
		dto.setId(party.getId());
		dto.setUuid(party.getUuid());
		dto.setVoided(party.getVoided());
		if (party.getLocation() != null) {
			dto.setLocationId(party.getLocation().getLocationId());
			dto.setLocationUuid(party.getLocation().getUuid());
			dto.setName(party.getLocation().getName());
			dto.setTags(party.getLocation().getTags() != null
			        ? party.getLocation().getTags().stream().map(LocationTag::getName).collect(Collectors.toList())
			        : Collections.emptyList());
		} else {
			dto.setTags(Collections.emptyList());
		}
		if (party.getStockSource() != null) {
			dto.setStockSourceId(party.getStockSource().getId());
			dto.setStockSourceUuid(party.getStockSource().getUuid());
			if (dto.getName() == null) {
				dto.setName(party.getStockSource().getName());
			}
			dto.setAcronym(party.getStockSource().getAcronym());
		}
		return dto;
	}
	
	@Override
	public PartyDTO newDelegate() {
		return new PartyDTO();
	}
	
	@Override
	public PartyDTO save(PartyDTO delegate) {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	public void purge(PartyDTO delegate, RequestContext context) throws ResponseException {
		delete(delegate, null, context);
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			description.addProperty("uuid");
			description.addProperty("name");
			description.addProperty("acronym");
			description.addProperty("locationUuid");
			description.addProperty("stockSourceUuid");
			description.addProperty("tags");
		}
		
		if (rep instanceof DefaultRepresentation) {
			description.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		}
		
		if (rep instanceof FullRepresentation) {
			description.addSelfLink();
		}
		
		if (rep instanceof RefRepresentation) {
			description.addProperty("uuid");
			description.addProperty("name");
		}
		
		return description;
	}
	
	@Override
	public Model getGETModel(Representation rep) {
		ModelImpl modelImpl = (ModelImpl) super.getGETModel(rep);
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("name", new StringProperty())
			        .property("acronym", new StringProperty()).property("locationUuid", new StringProperty())
			        .property("stockSourceUuid", new StringProperty()).property("tags", new ArrayProperty());
		}
		if (rep instanceof DefaultRepresentation) {}
		
		if (rep instanceof FullRepresentation) {}
		
		if (rep instanceof RefRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("name", new StringProperty());
		}
		
		return modelImpl;
	}
	
}
