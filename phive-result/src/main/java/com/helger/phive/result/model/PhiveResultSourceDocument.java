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

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phive.api.result.ValidationSourceDocument;

/**
 * The metadata of the source document that was validated, without its content.
 *
 * @param fileName
 *        The file name. May be <code>null</code>.
 * @param mimeType
 *        The MIME type. May not be <code>null</code>.
 * @param description
 *        The description. May be <code>null</code>.
 * @param size
 *        The size in bytes.
 * @param sha256
 *        The hex encoded SHA-256 hash of the content. May not be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record PhiveResultSourceDocument (@Nullable String fileName,
                                         @NonNull String mimeType,
                                         @Nullable String description,
                                         @Nonnegative long size,
                                         @NonNull String sha256)
{
  public PhiveResultSourceDocument
  {
    ValueEnforcer.notNull (mimeType, "MimeType");
    ValueEnforcer.isGE0 (size, "Size");
    ValueEnforcer.notNull (sha256, "SHA256");
  }

  /**
   * @param aDoc
   *        The source document to take the metadata from. May not be <code>null</code>.
   * @return The new object. Never <code>null</code>.
   */
  @NonNull
  public static PhiveResultSourceDocument create (@NonNull final ValidationSourceDocument aDoc)
  {
    ValueEnforcer.notNull (aDoc, "Doc");
    return new PhiveResultSourceDocument (aDoc.getFileName (),
                                          aDoc.getMimeType (),
                                          aDoc.getDescription (),
                                          aDoc.getSize (),
                                          aDoc.getSha256Hex ());
  }
}
