/*
 * Copyright (C) 2024-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.binary;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.stream.StreamHelper;

/**
 * A single content detector interface
 *
 * @author Philip Helger
 */
@Immutable
public interface IPhiveContentValidator
{
  /**
   * Check if the provided data matches the requirements.
   *
   * @param aData
   *        the data to check
   * @return <code>true</code> if the expected content was detected, <code>false</code> if not.
   */
  boolean isValidContent (@NonNull byte [] aData);

  /**
   * Check if the content of the provided input stream provider matches the requirements. Use this
   * for large content, because implementations only read as much as they need: a check of the
   * leading bytes only reads these bytes, a check of a ZIP archive reads it as a stream. The
   * default implementation reads the whole content and calls {@link #isValidContent(byte[])}.
   *
   * @param aContent
   *        The provider of the content to check. Each call of this method opens one input stream
   *        and closes it. May not be <code>null</code>.
   * @return <code>true</code> if the expected content was detected, <code>false</code> if not or
   *         if the content could not be read.
   * @since 13.0.2
   */
  default boolean isValidContent (@NonNull final IHasInputStream aContent)
  {
    ValueEnforcer.notNull (aContent, "Content");
    final byte [] aData = StreamHelper.getAllBytes (aContent);
    return aData != null && isValidContent (aData);
  }
}
