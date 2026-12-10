/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.web.controller;

import org.apache.commons.io.IOUtils;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.model.BatchJob;
import org.openmrs.module.stockmanagement.api.utils.FileUtil;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import org.apache.commons.lang3.time.DateFormatUtils;

@Controller("stockmanagement.BatchJobArtifactController")
@RequestMapping("/rest/" + RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID + "/batchjobartifact")
public class BatchJobArtifactController {
	
	@RequestMapping(method = RequestMethod.GET)
	public void getArtifact(@RequestParam(value = "id", required = true) String batchJobUuid,
	        @RequestParam(value = "download", required = false) String download, HttpServletResponse response)
	        throws IOException {
		boolean authenticated = Context.isAuthenticated();
		if (!authenticated) {
			response.setContentType("text/plain");
			response.getOutputStream().print(Context.getMessageSourceService().getMessage("stockmanagement.authrequired"));
			return;
		}
		StockManagementService stockManagementService = Context.getService(StockManagementService.class);
		BatchJob batchJob = stockManagementService.getBatchJobByUuid(batchJobUuid);
		if (batchJob == null) {
			response.setStatus(404);
			response.setContentType("text/plain");
			response.getOutputStream().print("Artifact not found");
			return;
		}
		
		boolean hasAccess = true;
		if (batchJob.getPrivilegeScope() != null) {
			if (!Context.hasPrivilege(batchJob.getPrivilegeScope())) {
				hasAccess = false;
			} else if (batchJob.getLocationScope() != null) {
				hasAccess = Privileges.ALL.contains(batchJob.getPrivilegeScope())
				        && Context.getService(UserRoleScopeService.class).userHasStockManagementPrivilege(
				            Context.getAuthenticatedUser(), batchJob.getLocationScope(), null, batchJob.getPrivilegeScope());
			}
		}
		
		if (!hasAccess) {
			response.setContentType("text/plain");
			response.getOutputStream().print(Context.getMessageSourceService().getMessage("stockmanagement.notauthorised"));
			return;
		}
		
		File pathToResource = new File(FileUtil.getBatchJobFolder(), batchJob.getUuid());
		if (!pathToResource.exists()) {
			response.setStatus(404);
			response.setContentType("text/plain");
			response.getOutputStream().print("Artifact file not found");
			return;
		}
		
		String contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
		
		if (download == null && batchJob.getOutputArtifactFileExt() != null) {
			switch (batchJob.getOutputArtifactFileExt()) {
				case "csv":
					contentType = "text/csv";
					break;
				case "pdf":
					contentType = "application/pdf";
					break;
				case "xls":
					contentType = "application/vnd.ms-excel";
					break;
				case ".xlsx":
					contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
					break;
				case "xml":
					contentType = "application/xml";
					break;
			}
		}
		
		FileSystemResource fileSystemResource = new FileSystemResource(pathToResource);
		response.setContentType(contentType);
		response.addHeader("Content-Disposition", "attachment;filename=\"" + getFileName(batchJob) + "\""); // custom header FileName=\"{1}\"
		response.getOutputStream().write(IOUtils.toByteArray(fileSystemResource.getInputStream()));
	}
	
	private String getFileName(BatchJob batchJob) {
		String fileName = batchJob.getDescription();
		if (fileName == null) {
			fileName = batchJob.getUuid();
		}
		if (fileName.length() > 30) {
			fileName = fileName.substring(0, 29);
		}
		fileName = fileName + "-" + DateFormatUtils.format(batchJob.getDateCreated(), "yyyyMMddHHmmss");
		if (batchJob.getOutputArtifactFileExt() != null) {
			fileName = fileName + "." + batchJob.getOutputArtifactFileExt();
		}
		return fileName.replace("\"", "");
	}
}
