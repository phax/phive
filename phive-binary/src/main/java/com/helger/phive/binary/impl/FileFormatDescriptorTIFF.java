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
package com.helger.phive.binary.impl;

import java.util.Map;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.mime.CMimeType;
import com.helger.phive.binary.AbstractFileFormatDescriptor;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;
import com.helger.phive.binary.validator.ImageContentValidator;
import com.helger.phive.binary.validator.LeadingBytesContentValidator;

/**
 * File format descriptor for TIFF
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class FileFormatDescriptorTIFF extends AbstractFileFormatDescriptor
{
  public static final String NAME = "Tagged Image File Format";
  // The byte order mark followed by the magic number 42 (TIFF) or 43 (BigTIFF) in that byte order
  private static final byte [] MIME_ID_TIFF_INTEL = { 'I', 'I', 42, 0 };
  private static final byte [] MIME_ID_TIFF_MOTOROLA = { 'M', 'M', 0, 42 };
  private static final byte [] MIME_ID_BIGTIFF_INTEL = { 'I', 'I', 43, 0 };
  private static final byte [] MIME_ID_BIGTIFF_MOTOROLA = { 'M', 'M', 0, 43 };

  @NonNull
  private static Map <EPhiveContentValidationMode, IPhiveContentValidator> _getContentValidators ()
  {
    final Map <EPhiveContentValidationMode, IPhiveContentValidator> ret = new CommonsHashMap <> ();
    ret.put (EPhiveContentValidationMode.LEADING_BYTES,
             new LeadingBytesContentValidator (MIME_ID_TIFF_INTEL,
                                               MIME_ID_TIFF_MOTOROLA,
                                               MIME_ID_BIGTIFF_INTEL,
                                               MIME_ID_BIGTIFF_MOTOROLA));
    ret.put (EPhiveContentValidationMode.FULL_PARSE, new ImageContentValidator ("tiff"));
    return ret;
  }

  public FileFormatDescriptorTIFF ()
  {
    super (NAME,
           "TIFF",
           new CommonsArrayList <> ("tif", "tiff"),
           new CommonsArrayList <> (CMimeType.IMAGE_TIFF.getAsString ()),
           _getContentValidators ());
  }
}
