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
package com.helger.phive.xml.source;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import javax.xml.transform.Source;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.WillNotClose;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.io.resource.IReadableResource;
import com.helger.xml.serialize.read.DOMReader;
import com.helger.xml.transform.TransformSourceFactory;

/**
 * Special ValidationSourceXML based on a complete {@link IReadableResource}.
 *
 * @author Philip Helger
 * @since 10.1.0
 */
@NotThreadSafe
public class ValidationSourceXMLReadableResource extends ValidationSourceXML
{
  private final IReadableResource m_aResource;

  public ValidationSourceXMLReadableResource (@NonNull final IReadableResource aResource)
  {
    this (aResource, aResource.getPath ());
  }

  /**
   * Constructor with an explicit system ID.
   *
   * @param aResource
   *        The resource with the XML. May not be <code>null</code>.
   * @param sSystemID
   *        The system ID to use. May be <code>null</code>.
   * @since 13.0.0
   */
  public ValidationSourceXMLReadableResource (@NonNull final IReadableResource aResource,
                                              @Nullable final String sSystemID)
  {
    // Read on demand only
    super (sSystemID, () -> DOMReader.readXMLDOM (aResource), false);
    m_aResource = aResource;
  }

  @NonNull
  public final IReadableResource getResource ()
  {
    return m_aResource;
  }

  @Override
  @NonNull
  public Source getAsTransformSource ()
  {
    // Use resource as TransformSource to get error line and column
    return TransformSourceFactory.create (m_aResource);
  }

  /**
   * {@inheritDoc} This is the resource, if it can be read multiple times.
   */
  /**
   * Write the original bytes of the resource, if it can be read multiple times. Otherwise the
   * parsed DOM is serialised.
   */
  @Override
  public void writeTo (@NonNull @WillNotClose final OutputStream aOS) throws IOException
  {
    ValueEnforcer.notNull (aOS, "OutputStream");
    final IHasInputStream aOriginal = getOriginalContent ();
    if (aOriginal == null)
      super.writeTo (aOS);
    else
      try (final InputStream aIS = aOriginal.getInputStream ())
      {
        if (aIS == null)
          throw new IOException ("Failed to open the resource " + m_aResource.getPath ());
        if (StreamHelper.copyInputStreamToOutputStream (aIS, aOS).isFailure ())
          throw new IOException ("Failed to copy the resource " + m_aResource.getPath ());
      }
  }

  @Override
  @Nullable
  public IHasInputStream getOriginalContent ()
  {
    return m_aResource.isReadMultiple () ? m_aResource : null;
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ()).append ("Resource", m_aResource).getToString ();
  }
}
