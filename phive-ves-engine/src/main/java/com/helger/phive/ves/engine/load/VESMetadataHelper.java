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
package com.helger.phive.ves.engine.load;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.phive.ves.v10.VesMetadataType;
import com.helger.phive.ves.v10.VesType;

/**
 * Validation and reading of the metadata of a VES.
 *
 * @author Philip Helger
 * @since 13.0.0 (was part of {@link VESLoader})
 */
@Immutable
public final class VESMetadataHelper
{
  /**
   * Metadata keys starting with this prefix are reserved for phive. They are loaded like all other
   * keys - their treatment is up to the application.
   *
   * @since 12.5.0
   */
  public static final String METADATA_KEY_RESERVED_PREFIX = "ves-";

  /**
   * The maximum length of a metadata key. Same as for SMP custom properties.
   *
   * @since 12.5.0
   */
  public static final int METADATA_KEY_MAX_LEN = 256;

  /**
   * The maximum length of a metadata value. Same as for SMP custom properties.
   *
   * @since 12.5.0
   */
  public static final int METADATA_VALUE_MAX_LEN = 256;

  private VESMetadataHelper ()
  {}

  /**
   * Check if the provided metadata key is valid or not. Valid keys have a length between 1 and
   * {@link #METADATA_KEY_MAX_LEN} and must only contain the characters a-z, A-Z, 0-9, dot, minus
   * or underscore. These are the same rules as for SMP custom property names.
   *
   * @param sKey
   *        The key to check. May be <code>null</code>.
   * @return <code>true</code> if the key is valid, <code>false</code> if not.
   * @since 12.5.0
   */
  public static boolean isValidMetadataKey (@Nullable final String sKey)
  {
    if (sKey == null)
      return false;
    final int nLen = sKey.length ();
    if (nLen == 0 || nLen > METADATA_KEY_MAX_LEN)
      return false;
    for (final char c : sKey.toCharArray ())
      if (!((c >= 'a' && c <= 'z') ||
            (c >= 'A' && c <= 'Z') ||
            (c >= '0' && c <= '9') ||
            c == '.' ||
            c == '-' ||
            c == '_'))
        return false;
    return true;
  }

  /**
   * Check if the provided metadata value is valid or not. Valid values have a length between 0 and
   * {@link #METADATA_VALUE_MAX_LEN} and must not contain newline characters ({@code \r},
   * {@code \n}) or the null character ({@code \0}). These are the same rules as for SMP custom
   * property values.
   *
   * @param sValue
   *        The value to check. May be <code>null</code>.
   * @return <code>true</code> if the value is valid, <code>false</code> if not.
   * @since 12.5.0
   */
  public static boolean isValidMetadataValue (@Nullable final String sValue)
  {
    if (sValue == null)
      return false;
    if (sValue.length () > METADATA_VALUE_MAX_LEN)
      return false;
    for (final char c : sValue.toCharArray ())
      if (c == '\r' || c == '\n' || c == '\0')
        return false;
    return true;
  }

  /**
   * Read the metadata entries of a VES. Values are trimmed before they are checked, keys are not.
   *
   * @param aSrcVes
   *        The source VES. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to add errors to. May not be <code>null</code>.
   * @return <code>null</code> if at least one metadata entry is invalid.
   */
  @Nullable
  static ICommonsOrderedMap <String, String> readMetadata (@NonNull final VesType aSrcVes,
                                                                    @NonNull final ErrorList aErrorList)
  {
    final ICommonsOrderedMap <String, String> ret = new CommonsLinkedHashMap <> ();
    boolean bError = false;
    for (final VesMetadataType aSrcMetadata : aSrcVes.getMetadata ())
    {
      final String sKey = aSrcMetadata.getKey ();
      final String sValue = StringHelper.getNotNull (StringHelper.trim (aSrcMetadata.getValue ()));
      if (!isValidMetadataKey (sKey))
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorText ("The 'metadata' key '" +
                                               sKey +
                                               "' is invalid. It must have 1 to " +
                                               METADATA_KEY_MAX_LEN +
                                               " characters and may only contain the characters a-z, A-Z, 0-9, dot, minus and underscore")
                                   .build ());
        bError = true;
      }
      else
        if (ret.containsKey (sKey))
        {
          aErrorList.add (SingleError.builderError ()
                                     .errorText ("The 'metadata' key '" + sKey + "' is contained more than once")
                                     .build ());
          bError = true;
        }
        else
          if (!isValidMetadataValue (sValue))
          {
            aErrorList.add (SingleError.builderError ()
                                       .errorText ("The value of the 'metadata' key '" +
                                                   sKey +
                                                   "' is invalid. It may have at most " +
                                                   METADATA_VALUE_MAX_LEN +
                                                   " characters and must not contain line breaks or the null character")
                                       .build ());
            bError = true;
          }
          else
          {
            // Keys starting with METADATA_KEY_RESERVED_PREFIX are loaded as well
            ret.put (sKey, sValue);
          }
    }
    return bError ? null : ret;
  }
}
