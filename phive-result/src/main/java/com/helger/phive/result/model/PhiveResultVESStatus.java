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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;

/**
 * The status of the VES that was used for validation.
 *
 * @param lastModification
 *        The last modification of the status. May not be <code>null</code>.
 * @param type
 *        The ID of the status type at the time of the validation. May not be <code>null</code>.
 * @param validFrom
 *        The start of the validity period. May be <code>null</code>.
 * @param validTo
 *        The end of the validity period. May be <code>null</code>.
 * @param deprecationReason
 *        The deprecation reason. May be <code>null</code>.
 * @param replacementVESID
 *        The replacement VESID. May be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveResultVESStatus (@NonNull OffsetDateTime lastModification,
                                    @NonNull String type,
                                    @Nullable OffsetDateTime validFrom,
                                    @Nullable OffsetDateTime validTo,
                                    @Nullable String deprecationReason,
                                    @Nullable String replacementVESID)
{
  public PhiveResultVESStatus
  {
    ValueEnforcer.notNull (lastModification, "LastModification");
    ValueEnforcer.notNull (type, "Type");
  }
}
