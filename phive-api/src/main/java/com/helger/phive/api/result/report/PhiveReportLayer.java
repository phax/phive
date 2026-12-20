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

import java.util.List;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * A single validation layer in a report, with all texts already resolved.
 *
 * @param index
 *        The 1-based index of the layer.
 * @param artifactTypeName
 *        The name of the validation type. May not be <code>null</code>.
 * @param artifactPath
 *        The path of the validation artefact. May not be <code>null</code>.
 * @param validity
 *        The validity of the layer. May not be <code>null</code>.
 * @param validityText
 *        The label of the validity. May not be <code>null</code>.
 * @param durationText
 *        The duration including the unit. May not be <code>null</code>.
 * @param showLocationColumn
 *        <code>true</code> if at least one row has a location.
 * @param showTestColumn
 *        <code>true</code> if at least one row has a test.
 * @param rows
 *        The error rows. Empty if the layer was not executed. May not be <code>null</code>. An
 *        unmodifiable copy is stored.
 * @author Philip Helger
 * @since 13.0.0
 */
@NotThreadSafe
public record PhiveReportLayer (int index,
                                @NonNull String artifactTypeName,
                                @NonNull String artifactPath,
                                @NonNull EExtendedValidity validity,
                                @NonNull String validityText,
                                @NonNull String durationText,
                                boolean showLocationColumn,
                                boolean showTestColumn,
                                @NonNull List <PhiveReportRow> rows)
{
  public PhiveReportLayer
  {
    rows = List.copyOf (rows);
  }

  /**
   * @return <code>true</code> if the layer was executed, <code>false</code> if it was skipped or
   *         does not apply.
   */
  public boolean isExecuted ()
  {
    return !validity.isSkipped () && !validity.isNotApplicable ();
  }
}
