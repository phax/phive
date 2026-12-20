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

import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;

/**
 * The location of a single error.
 *
 * @param resourceID
 *        The resource ID (e.g. file name). May be <code>null</code>.
 * @param lineNumber
 *        The 1-based line number. May be <code>null</code>.
 * @param columnNumber
 *        The 1-based column number. May be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveResultLocation (@Nullable String resourceID,
                                   @Nullable Integer lineNumber,
                                   @Nullable Integer columnNumber)
{}
