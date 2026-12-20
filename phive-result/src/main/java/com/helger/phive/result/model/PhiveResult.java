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

import java.time.OffsetDateTime;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * The format independent representation of a validation result list, as it is written to JSON and
 * XML. Create it with {@link com.helger.phive.result.PhiveResultCreator} and convert it back with
 * {@link com.helger.phive.result.PhiveResultRestorer}.
 *
 * @param formatVersion
 *        The format version. May not be <code>null</code>. See
 *        {@link com.helger.phive.result.CPhiveResult#FORMAT_VERSION}.
 * @param validationDateTime
 *        The date and time of the validation. May be <code>null</code>.
 * @param validationSource
 *        The validation source. May be <code>null</code>.
 * @param sourceDocument
 *        The metadata of the source document. May be <code>null</code>.
 * @param ves
 *        The VES used. May be <code>null</code>.
 * @param validity
 *        The overall validity. May not be <code>null</code>.
 * @param success
 *        <code>true</code> if the overall validity is valid.
 * @param interrupted
 *        <code>true</code> if the validation was interrupted, because a layer failed.
 * @param mostSevereErrorLevel
 *        The most severe error level as a string. May be <code>null</code>.
 * @param results
 *        The results of all validation layers. May not be <code>null</code>. An unmodifiable copy
 *        is stored.
 * @param durationMS
 *        The overall duration in milliseconds. May be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@NotThreadSafe
public record PhiveResult (@NonNull String formatVersion,
                           @Nullable OffsetDateTime validationDateTime,
                           @Nullable PhiveResultSource validationSource,
                           @Nullable PhiveResultSourceDocument sourceDocument,
                           @Nullable PhiveResultVES ves,
                           @NonNull EExtendedValidity validity,
                           boolean success,
                           boolean interrupted,
                           @Nullable String mostSevereErrorLevel,
                           @NonNull List <PhiveResultLayer> results,
                           @Nullable Long durationMS)
{
  public PhiveResult
  {
    ValueEnforcer.notNull (formatVersion, "FormatVersion");
    ValueEnforcer.notNull (validity, "Validity");
    results = List.copyOf (results);
  }
}
