/*
 * Copyright 2016-2017 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.samples.petclinic.rest.controller;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.mapper.OwnerMapper;
import org.springframework.samples.petclinic.model.Owner;
import org.springframework.samples.petclinic.model.Vet;
import org.springframework.samples.petclinic.rest.advice.ExceptionControllerAdvice;
import org.springframework.samples.petclinic.rest.controller.v1.OwnerRestControllerV1;
import org.springframework.samples.petclinic.rest.controller.v1.VetRestControllerV1;
import org.springframework.samples.petclinic.rest.dto.OwnerDto;
import org.springframework.samples.petclinic.service.ClinicService;
import org.springframework.samples.petclinic.service.clinicService.ApplicationTestConfig;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Authorization tests verifying that method-level security ({@code @PreAuthorize}) denials are reported as
 * {@code 403 Forbidden} rather than {@code 500 Internal Server Error}.
 * <p>
 * Before {@link ExceptionControllerAdvice} handled {@link org.springframework.security.access.AccessDeniedException}
 * explicitly, an authenticated user calling an endpoint they were not authorized for received a 500 (the denial was
 * swallowed by the generic exception handler). These tests pin the correct 403 behaviour and guard against regression.
 */
@SpringBootTest
@ContextConfiguration(classes = ApplicationTestConfig.class)
@WebAppConfiguration
class AccessDeniedAuthorizationTest {

	private static final String ACCESS_DENIED_DETAIL = "You do not have permission to perform this operation";

	@Autowired
	private OwnerRestControllerV1 ownerRestControllerV1;

	@Autowired
	private VetRestControllerV1 vetRestControllerV1;

	@Autowired
	private OwnerMapper ownerMapper;

	@MockitoBean
	private ClinicService clinicService;

	private MockMvc ownerMockMvc;

	private MockMvc vetMockMvc;

	@BeforeEach
	void setup() {
		this.ownerMockMvc = MockMvcBuilders.standaloneSetup(ownerRestControllerV1)
			.setControllerAdvice(new ExceptionControllerAdvice())
			.build();
		this.vetMockMvc = MockMvcBuilders.standaloneSetup(vetRestControllerV1)
			.setControllerAdvice(new ExceptionControllerAdvice())
			.build();
	}

	private Owner sampleOwner() {
		OwnerDto dto = new OwnerDto();
		dto.id(1).firstName("George").lastName("Franklin").address("110 W. Liberty St.").city("Madison")
			.telephone("6085551023");
		return ownerMapper.toOwner(dto);
	}

	@Test
	@WithMockUser(roles = "VET_ADMIN") // owner endpoints require OWNER_ADMIN
	void getOwnerWithWrongRoleIsForbidden() throws Exception {
		// No service stub: access must be denied before the controller reaches ClinicService.
		this.ownerMockMvc.perform(get("/api/owners/1").accept(MediaType.APPLICATION_JSON_VALUE))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.detail").value(ACCESS_DENIED_DETAIL));
	}

	@Test
	@WithMockUser(roles = "OWNER_ADMIN")
	void getOwnerWithCorrectRoleIsOk() throws Exception {
		given(this.clinicService.findOwnerById(1)).willReturn(sampleOwner());

		this.ownerMockMvc.perform(get("/api/owners/1").accept(MediaType.APPLICATION_JSON_VALUE))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(1));
	}

	@Test
	@WithMockUser(roles = "OWNER_ADMIN") // vet endpoints require VET_ADMIN
	void listVetsWithWrongRoleIsForbidden() throws Exception {
		this.vetMockMvc.perform(get("/api/vets").accept(MediaType.APPLICATION_JSON_VALUE))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.detail").value(ACCESS_DENIED_DETAIL));
	}

	@Test
	@WithMockUser(roles = "VET_ADMIN")
	void listVetsWithCorrectRoleIsOk() throws Exception {
		Vet vet = new Vet();
		vet.setId(1);
		vet.setFirstName("James");
		vet.setLastName("Carter");
		given(this.clinicService.findAllVets()).willReturn(List.of(vet));

		this.vetMockMvc.perform(get("/api/vets").accept(MediaType.APPLICATION_JSON_VALUE))
			.andExpect(status().isOk());
	}
}
