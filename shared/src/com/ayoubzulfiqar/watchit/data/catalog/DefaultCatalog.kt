package com.ayoubzulfiqar.watchit.data.catalog

import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

object DefaultCatalog {
    /**
     * Catalog of default preloaded sites.
     * All default sites removed as requested so users can add their own custom sites.
     */
    val sites: List<SiteConfig> = emptyList()
}
