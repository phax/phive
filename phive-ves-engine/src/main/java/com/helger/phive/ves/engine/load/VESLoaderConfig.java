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
package com.helger.phive.ves.engine.load;

import java.time.OffsetDateTime;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.builder.IBuilder;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;

/**
 * The immutable configuration of a {@link VESLoader}.
 *
 * @author Philip Helger
 * @since 13.0.0 (previously the setters of {@link VESLoader})
 */
@Immutable
public final class VESLoaderConfig
{
  /**
   * By default requirements are loaded eagerly, so that loading errors are reported when loading
   * and the loaded VES can be used from multiple threads.
   */
  public static final boolean DEFAULT_USE_EAGER_REQUIREMENT_LOADING = true;
  /** By default pseudo versions are resolved */
  public static final boolean DEFAULT_RESOLVE_PSEUDO_VERSIONS = true;

  private final IVESLoaderXSD m_aLoaderXSD;
  private final IVESLoaderSchematron m_aLoaderSchematron;
  private final IVESLoaderEdifact m_aLoaderEdifact;
  private final boolean m_bUseEagerRequirementLoading;
  private final boolean m_bResolvePseudoVersions;
  private final OffsetDateTime m_aPseudoVersionCheckDateTime;
  private final IVESRequirementResolver m_aRequirementResolver;

  VESLoaderConfig (@Nullable final IVESLoaderXSD aLoaderXSD,
                   @Nullable final IVESLoaderSchematron aLoaderSchematron,
                   @Nullable final IVESLoaderEdifact aLoaderEdifact,
                   final boolean bUseEagerRequirementLoading,
                   final boolean bResolvePseudoVersions,
                   @Nullable final OffsetDateTime aPseudoVersionCheckDateTime,
                   @Nullable final IVESRequirementResolver aRequirementResolver)
  {
    m_aLoaderXSD = aLoaderXSD;
    m_aLoaderSchematron = aLoaderSchematron;
    m_aLoaderEdifact = aLoaderEdifact;
    m_bUseEagerRequirementLoading = bUseEagerRequirementLoading;
    m_bResolvePseudoVersions = bResolvePseudoVersions;
    m_aPseudoVersionCheckDateTime = aPseudoVersionCheckDateTime;
    m_aRequirementResolver = aRequirementResolver;
  }

  /**
   * @return The loader for XML Schemas. May be <code>null</code>.
   */
  @Nullable
  public IVESLoaderXSD getLoaderXSD ()
  {
    return m_aLoaderXSD;
  }

  /**
   * @return The loader for Schematrons. May be <code>null</code>.
   */
  @Nullable
  public IVESLoaderSchematron getLoaderSchematron ()
  {
    return m_aLoaderSchematron;
  }

  /**
   * @return The loader for EDIFACT. May be <code>null</code>.
   */
  @Nullable
  public IVESLoaderEdifact getLoaderEdifact ()
  {
    return m_aLoaderEdifact;
  }

  /**
   * @return <code>true</code> if requirements are loaded when loading the VES, <code>false</code>
   *         if they are loaded on first use.
   */
  public boolean isUseEagerRequirementLoading ()
  {
    return m_bUseEagerRequirementLoading;
  }

  /**
   * @return <code>true</code> if pseudo versions (like <code>latest</code>) are resolved.
   */
  public boolean isResolvePseudoVersions ()
  {
    return m_bResolvePseudoVersions;
  }

  /**
   * @return The date and time to resolve the "active" pseudo versions for. May be
   *         <code>null</code> to use the current date and time.
   */
  @Nullable
  public OffsetDateTime getPseudoVersionCheckDateTime ()
  {
    return m_aPseudoVersionCheckDateTime;
  }

  /**
   * @return The requirement resolver, that is asked for requirements not found in the repository.
   *         May be <code>null</code>.
   */
  @Nullable
  public IVESRequirementResolver getRequirementResolver ()
  {
    return m_aRequirementResolver;
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("LoaderXSD", m_aLoaderXSD)
                                       .append ("LoaderSchematron", m_aLoaderSchematron)
                                       .append ("LoaderEdifact", m_aLoaderEdifact)
                                       .append ("UseEagerRequirementLoading", m_bUseEagerRequirementLoading)
                                       .append ("ResolvePseudoVersions", m_bResolvePseudoVersions)
                                       .append ("PseudoVersionCheckDateTime", m_aPseudoVersionCheckDateTime)
                                       .append ("RequirementResolver", m_aRequirementResolver)
                                       .getToString ();
  }

  /**
   * @return The default configuration with the default XSD and Schematron loaders. Never
   *         <code>null</code>.
   */
  @NonNull
  public static VESLoaderConfig createDefault ()
  {
    return builder ().build ();
  }

  /**
   * @return A new builder with the default settings. Never <code>null</code>.
   */
  @NonNull
  public static Builder builder ()
  {
    return new Builder ();
  }

  /**
   * @param aSrc
   *        The configuration to copy. May not be <code>null</code>.
   * @return A new builder with the settings of the provided configuration. Never
   *         <code>null</code>.
   */
  @NonNull
  public static Builder builder (@NonNull final VESLoaderConfig aSrc)
  {
    return new Builder (aSrc);
  }

  /**
   * Builder for {@link VESLoaderConfig}.
   *
   * @author Philip Helger
   */
  @NotThreadSafe
  public static final class Builder implements IBuilder <VESLoaderConfig>
  {
    private IVESLoaderXSD m_aLoaderXSD = new DefaultVESLoaderXSD ();
    private IVESLoaderSchematron m_aLoaderSchematron = new DefaultVESLoaderSchematron ();
    private IVESLoaderEdifact m_aLoaderEdifact;
    private boolean m_bUseEagerRequirementLoading = DEFAULT_USE_EAGER_REQUIREMENT_LOADING;
    private boolean m_bResolvePseudoVersions = DEFAULT_RESOLVE_PSEUDO_VERSIONS;
    private OffsetDateTime m_aPseudoVersionCheckDateTime;
    private IVESRequirementResolver m_aRequirementResolver;

    Builder ()
    {}

    Builder (@NonNull final VESLoaderConfig aSrc)
    {
      ValueEnforcer.notNull (aSrc, "Src");
      m_aLoaderXSD = aSrc.m_aLoaderXSD;
      m_aLoaderSchematron = aSrc.m_aLoaderSchematron;
      m_aLoaderEdifact = aSrc.m_aLoaderEdifact;
      m_bUseEagerRequirementLoading = aSrc.m_bUseEagerRequirementLoading;
      m_bResolvePseudoVersions = aSrc.m_bResolvePseudoVersions;
      m_aPseudoVersionCheckDateTime = aSrc.m_aPseudoVersionCheckDateTime;
      m_aRequirementResolver = aSrc.m_aRequirementResolver;
    }

    @NonNull
    public Builder loaderXSD (@Nullable final IVESLoaderXSD a)
    {
      m_aLoaderXSD = a;
      return this;
    }

    @NonNull
    public Builder loaderSchematron (@Nullable final IVESLoaderSchematron a)
    {
      m_aLoaderSchematron = a;
      return this;
    }

    @NonNull
    public Builder loaderEdifact (@Nullable final IVESLoaderEdifact a)
    {
      m_aLoaderEdifact = a;
      return this;
    }

    @NonNull
    public Builder useEagerRequirementLoading (final boolean b)
    {
      m_bUseEagerRequirementLoading = b;
      return this;
    }

    @NonNull
    public Builder resolvePseudoVersions (final boolean b)
    {
      m_bResolvePseudoVersions = b;
      return this;
    }

    @NonNull
    public Builder pseudoVersionCheckDateTime (@Nullable final OffsetDateTime a)
    {
      m_aPseudoVersionCheckDateTime = a;
      return this;
    }

    @NonNull
    public Builder requirementResolver (@Nullable final IVESRequirementResolver a)
    {
      m_aRequirementResolver = a;
      return this;
    }

    @NonNull
    public VESLoaderConfig build ()
    {
      return new VESLoaderConfig (m_aLoaderXSD,
                                  m_aLoaderSchematron,
                                  m_aLoaderEdifact,
                                  m_bUseEagerRequirementLoading,
                                  m_bResolvePseudoVersions,
                                  m_aPseudoVersionCheckDateTime,
                                  m_aRequirementResolver);
    }
  }
}
