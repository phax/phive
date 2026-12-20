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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;

/**
 * The validation source that was validated.
 *
 * @param sourceTypeID
 *        The type ID of the validation source. May not be <code>null</code>.
 * @param systemID
 *        The system ID (e.g. file name). May be <code>null</code>.
 * @param partialSource
 *        <code>true</code> if it is a partial source.
 * @param payloadBase64
 *        The Base64 encoded content of the source. May be <code>null</code> if the content is not
 *        contained.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveResultSource (@NonNull String sourceTypeID,
                                 @Nullable String systemID,
                                 boolean partialSource,
                                 @Nullable String payloadBase64)
{
  public PhiveResultSource
  {
    ValueEnforcer.notNull (sourceTypeID, "SourceTypeID");
  }
}
