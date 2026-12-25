package model;

import java.util.concurrent.ThreadLocalRandom;

// Il prodotto identifica anche la specializzazione della zona commerciale.
public enum Product
{
    CLOTHING, GROCERIES, FURNITURE;

    public static Product random()
    {
        Product[] products = values();
        return products[ThreadLocalRandom.current().nextInt(products.length)];
    }
}
