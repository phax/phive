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
package com.helger.phive.api.result.report;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;

/**
 * A single error row of a validation layer in a report, with all texts already resolved.
 *
 * @param severity
 *        The severity category. May not be <code>null</code>.
 * @param severityText
 *        The label of the severity. May not be <code>null</code>.
 * @param errorID
 *        The error ID. May be <code>null</code>.
 * @param fieldName
 *        The error field name. May be <code>null</code>.
 * @param locationText
 *        The error location as text (<code>resource:line:column</code>). May be <code>null</code>.
 * @param errorText
 *        The error text in the display locale. May be <code>null</code>.
 * @param test
 *        The test that failed, as provided by the error test extractor. May be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveReportRow (@NonNull EPhiveReportSeverity severity,
                              @NonNull String severityText,
                              @Nullable String errorID,
                              @Nullable String fieldName,
                              @Nullable String locationText,
                              @Nullable String errorText,
                              @Nullable String test)
{}
