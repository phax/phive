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
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * The summary of a report, with all texts already resolved.
 *
 * @param validity
 *        The overall validity. May not be <code>null</code>.
 * @param validityText
 *        The label of the overall validity. May not be <code>null</code>.
 * @param interrupted
 *        <code>true</code> if the validation was interrupted.
 * @param highestSeverityText
 *        The label of the highest severity. May not be <code>null</code>.
 * @param warningCount
 *        The number of warnings.
 * @param errorCount
 *        The number of errors.
 * @param durationText
 *        The overall duration including the unit. May be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveReportSummary (@NonNull EExtendedValidity validity,
                                  @NonNull String validityText,
                                  boolean interrupted,
                                  @NonNull String highestSeverityText,
                                  int warningCount,
                                  int errorCount,
                                  @Nullable String durationText)
{}
