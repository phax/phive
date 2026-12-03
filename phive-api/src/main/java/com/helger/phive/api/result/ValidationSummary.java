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
package com.helger.phive.api.result;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.phive.api.severity.PhiveSeverityHelper;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * Derived counters across an entire {@link ValidationResultList}. Created via
 * {@link #create(ValidationResultList)}. Since 13.0.0 it is a record; the getters are kept.
 *
 * @param warningCount
 *        The number of warnings.
 * @param errorCount
 *        The number of errors.
 * @param validationInterrupted
 *        <code>true</code> if at least one layer was skipped.
 * @param mostSevereErrorLevel
 *        The most severe error level. May not be <code>null</code>.
 * @author Philip Helger
 * @since 12.0.0
 */
@Immutable
public record ValidationSummary (@Nonnegative int warningCount,
                                 @Nonnegative int errorCount,
                                 boolean validationInterrupted,
                                 @NonNull IErrorLevel mostSevereErrorLevel)
{
  public ValidationSummary
  {
    ValueEnforcer.isGE0 (warningCount, "WarningCount");
    ValueEnforcer.isGE0 (errorCount, "ErrorCount");
    ValueEnforcer.notNull (mostSevereErrorLevel, "MostSevereErrorLevel");
  }

  /**
   * @return The number of items considered a warning. Always &ge; 0.
   */
  @Nonnegative
  public int getWarningCount ()
  {
    return warningCount;
  }

  /**
   * @return The number of items considered an error. Always &ge; 0.
   */
  @Nonnegative
  public int getErrorCount ()
  {
    return errorCount;
  }

  /**
   * @return <code>true</code> if at least one layer was skipped, because a previous layer failed.
   */
  public boolean isValidationInterrupted ()
  {
    return validationInterrupted;
  }

  /**
   * @return The most severe error level across all layers. Never <code>null</code>.
   */
  @NonNull
  public IErrorLevel getMostSevereErrorLevel ()
  {
    return mostSevereErrorLevel;
  }

  @NonNull
  public static ValidationSummary create (@NonNull final ValidationResultList aValidationResultList)
  {
    ValueEnforcer.notNull (aValidationResultList, "ValidationResultList");

    // Calculate overalls
    int nWarnings = 0;
    int nErrors = 0;
    boolean bValidationInterrupted = false;
    IErrorLevel aMostSevere = EErrorLevel.LOWEST;

    for (final ValidationResult aVR : aValidationResultList)
    {
      final EExtendedValidity eValidity = aVR.getValidity ();
      if (eValidity.isSkipped ())
      {
        bValidationInterrupted = true;
      }

      for (final IError aError : aVR.getErrorList ())
      {
        if (aError.getErrorLevel ().isGT (aMostSevere))
          aMostSevere = aError.getErrorLevel ();

        if (PhiveSeverityHelper.isConsideredError (aError.getErrorLevel ()))
          nErrors++;
        else
          if (PhiveSeverityHelper.isConsideredWarning (aError.getErrorLevel ()))
            nWarnings++;
      }
    }

    return new ValidationSummary (nWarnings, nErrors, bValidationInterrupted, aMostSevere);
  }
}
