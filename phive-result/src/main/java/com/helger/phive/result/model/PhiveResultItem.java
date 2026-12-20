/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.result.model;

import java.time.LocalDateTime;

import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;

/**
 * A single error (or warning, or information) of a validation layer.
 *
 * @param errorDateTime
 *        The date and time of the error. May be <code>null</code>.
 * @param errorLevel
 *        The error level as a string (see
 *        {@link com.helger.phive.result.PhiveResultHelper#getErrorLevelValue}). May be
 *        <code>null</code>.
 * @param errorID
 *        The error ID (e.g. the ID of the Schematron assertion). May be <code>null</code>.
 * @param errorFieldName
 *        The error field name. May be <code>null</code>.
 * @param errorLocation
 *        The error location. May be <code>null</code>.
 * @param test
 *        The test that failed (e.g. the Schematron test). May be <code>null</code>.
 * @param errorText
 *        The error text in the requested locale. May be <code>null</code>.
 * @param exception
 *        The linked exception. May be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveResultItem (@Nullable LocalDateTime errorDateTime,
                               @Nullable String errorLevel,
                               @Nullable String errorID,
                               @Nullable String errorFieldName,
                               @Nullable PhiveResultLocation errorLocation,
                               @Nullable String test,
                               @Nullable String errorText,
                               @Nullable PhiveResultException exception)
{}
