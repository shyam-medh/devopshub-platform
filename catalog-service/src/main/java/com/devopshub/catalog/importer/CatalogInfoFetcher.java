package com.devopshub.catalog.importer;

import java.net.URI;

/** Downloads a catalog-info.yaml document. Abstracted so tests never touch the network. */
public interface CatalogInfoFetcher {

    String fetch(URI uri);
}
