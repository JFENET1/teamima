package br.teamima;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Pedidos que a Teamima não faz: conteúdo sexual. Vale para o texto em português e para a tradução. */
public class Filtro {
    static final Pattern NAO = Pattern.compile("\\b(nu|nus|nua|nuas|nud\\w*|pelad\\w+|despid\\w+|sem roupas?|sex\\w*|porn\\w*|erotic\\w*|hentai|nsfw|topless|lingerie|sensua\\w*|seios?|peitos? de fora|mamilos?|genita\\w*|penis|vagina\\w*|bunda\\w*|orgasm\\w*|fetich\\w*|naked|undress\\w*|unclothed|breasts?|nipples?|fetish\\w*|without clothes|no clothes)\\b");
    public static boolean bloqueia(String s) {
        return NAO.matcher(Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "")).find();
    }
}
