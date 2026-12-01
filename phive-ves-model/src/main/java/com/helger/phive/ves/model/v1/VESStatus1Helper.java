/*
 * Copyright (C) 2023-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.ves.model.v1;

import java.time.OffsetDateTime;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.helper.PDTFactory;
import com.helger.datetime.xml.XMLOffsetDateTime;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.phive.api.executorset.status.EValidationExecutorStatusType;
import com.helger.phive.api.executorset.status.IValidationExecutorSetStatus;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatusHistoryItem;
import com.helger.phive.ves.v10.VesStatusReplacementType;
import com.helger.phive.ves.v10.VesStatusType;

/**
 * Utility class for VES Status v1
 *
 * @author Philip Helger
 */
public final class VESStatus1Helper
{
  private static final Logger LOGGER = LoggerFactory.getLogger (VESStatus1Helper.class);

  private VESStatus1Helper ()
  {}

  @Nullable
  private static OffsetDateTime _toODT (@Nullable final XMLOffsetDateTime a)
  {
    return a == null ? null : a.toOffsetDateTime ();
  }

  /**
   * Convert the JAXB VES status into the generic status. An invalid replacement VESID is logged and
   * ignored.
   *
   * @param aVESStatus
   *        The JAXB VES status. May not be <code>null</code>.
   * @return The converted status. Never <code>null</code>.
   * @see #convert(VesStatusType, ErrorList)
   */
  @NonNull
  public static IValidationExecutorSetStatus convert (@NonNull final VesStatusType aVESStatus)
  {
    final ErrorList aErrorList = new ErrorList ();
    final IValidationExecutorSetStatus ret = convert (aVESStatus, aErrorList);
    for (final IError aError : aErrorList)
      LOGGER.error (aError.getAsStringLocaleIndepdent ());
    return ret;
  }

  /**
   * Convert the JAXB VES status into the generic status. An invalid replacement VESID is added as an
   * error to the provided error list and not part of the returned status.
   *
   * @param aVESStatus
   *        The JAXB VES status. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return The converted status. Never <code>null</code>.
   * @since 12.5.0
   */
  @NonNull
  public static IValidationExecutorSetStatus convert (@NonNull final VesStatusType aVESStatus,
                                                      @NonNull final ErrorList aErrorList)
  {
    ValueEnforcer.notNull (aVESStatus, "VESStatus");
    ValueEnforcer.notNull (aErrorList, "ErrorList");

    final EValidationExecutorStatusType eType;
    // Determine the status type
    final OffsetDateTime aCheckDT = PDTFactory.getCurrentOffsetDateTime ();
    final OffsetDateTime aValidFrom = _toODT (aVESStatus.getValidFrom ());
    final OffsetDateTime aValidTo = _toODT (aVESStatus.getValidTo ());
    // Already valid?
    if (aValidFrom != null && aCheckDT.isBefore (aValidFrom))
      eType = EValidationExecutorStatusType.NOT_YET_ACTIVE;
    else
      // Still valid?
      if (aValidTo != null && aCheckDT.isAfter (aValidTo))
        eType = EValidationExecutorStatusType.EXPIRED;
      else
        // Deprecated?
        if (aVESStatus.isDeprecated () != null && aVESStatus.isDeprecated ().booleanValue ())
          eType = EValidationExecutorStatusType.DEPRECATED;
        else
          eType = EValidationExecutorStatusType.VALID;

    // Is a replacement ID present?
    DVRCoordinate aReplacementVESID = null;
    final VesStatusReplacementType aReplacement = aVESStatus.getReplacement ();
    if (aReplacement != null)
    {
      try
      {
        aReplacementVESID = DVRCoordinate.create (aReplacement.getGroupId (),
                                                  aReplacement.getArtifactId (),
                                                  aReplacement.getVersion (),
                                                  aReplacement.getClassifier ());
      }
      catch (final DVRVersionException | IllegalArgumentException ex)
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorFieldName ("replacement")
                                   .errorText ("The replacement VESID '" +
                                               aReplacement.getGroupId () +
                                               ":" +
                                               aReplacement.getArtifactId () +
                                               ":" +
                                               aReplacement.getVersion () +
                                               (aReplacement.getClassifier () != null ? ":" +
                                                                                        aReplacement.getClassifier ()
                                                                                      : "") +
                                               "' is invalid: " +
                                               ex.getMessage ())
                                   .linkedException (ex)
                                   .build ());
      }
    }

    // Read history items
    final ICommonsList <ValidationExecutorSetStatusHistoryItem> aHistoryItems = new CommonsArrayList <> ();
    for (final var aHI : aVESStatus.getHistory ().getHistoryItem ())
    {
      aHistoryItems.add (ValidationExecutorSetStatusHistoryItem.builder ()
                                                               .changeDateTime (aHI.getChangeDateTime ())
                                                               .author (aHI.getAuthor ())
                                                               .changeCode (aHI.getChangeCode ())
                                                               .text (aHI.getValue ())
                                                               .build ());
    }

    return ValidationExecutorSetStatus.builder ()
                                      .statusLastModification (aVESStatus.getStatusLastModified ())
                                      .type (eType)
                                      .validFrom (aValidFrom)
                                      .validTo (aValidTo)
                                      .deprecationReason (aVESStatus.getDeprecationReason ())
                                      .replacementVESID (aReplacementVESID)
                                      .historyItems (aHistoryItems)
                                      .build ();
  }
}
