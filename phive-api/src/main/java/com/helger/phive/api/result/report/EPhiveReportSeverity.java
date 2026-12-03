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

import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.phive.api.severity.PhiveSeverityHelper;

/**
 * The severity category of a single error in a report, based on {@link PhiveSeverityHelper}.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
public enum EPhiveReportSeverity
{
  ERROR (EPhiveResultLabel.SEVERITY_ERROR),
  WARNING (EPhiveResultLabel.SEVERITY_WARNING),
  SUCCESS (EPhiveResultLabel.SEVERITY_SUCCESS);

  private final EPhiveResultLabel m_eLabel;

  EPhiveReportSeverity (@NonNull final EPhiveResultLabel eLabel)
  {
    m_eLabel = eLabel;
  }

  /**
   * @return The label to display. Never <code>null</code>.
   */
  @NonNull
  public EPhiveResultLabel getLabel ()
  {
    return m_eLabel;
  }

  /**
   * @param aErrorLevel
   *        The error level to categorise. May not be <code>null</code>.
   * @return The matching severity category. Never <code>null</code>.
   */
  @NonNull
  public static EPhiveReportSeverity getFromErrorLevel (@NonNull final IErrorLevel aErrorLevel)
  {
    if (PhiveSeverityHelper.isConsideredError (aErrorLevel))
      return ERROR;
    if (PhiveSeverityHelper.isConsideredWarning (aErrorLevel))
      return WARNING;
    return SUCCESS;
  }
}
