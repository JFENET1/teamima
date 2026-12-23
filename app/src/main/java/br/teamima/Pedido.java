package br.teamima;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/** Lê o texto em português e descobre sujeito + cor/clima. Mesma lógica do teamima.py. */
public class Pedido {
    public static class Item {
        public int id; public String nome; String[] sin; public Set<Integer> attr = new HashSet<>();
    }
    public static class Vocab {
        public final List<Item> suj = new ArrayList<>(), atr = new ArrayList<>();
        public Vocab(InputStream in) throws IOException {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l; (l = r.readLine()) != null; ) {
                if (l.isEmpty() || l.startsWith("#")) continue;
                String[] p = l.split(";", -1);
                Item i = new Item(); i.id = Integer.parseInt(p[1]); i.nome = p[2]; i.sin = p[3].split(",");
                for (String a : p[4].split(",")) if (!a.isEmpty()) i.attr.add(Integer.parseInt(a));
                (p[0].equals("S") ? suj : atr).add(i);
            }
        }
        public Item atributo(int id) { for (Item i : atr) if (i.id == id) return i; return null; }
    }
    public Item suj, atr;
    public String aviso = "";

    static String norm(String s) {
        s = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return " " + s.replaceAll("[^a-z0-9]+", " ").trim() + " ";
    }
    public Pedido(String texto, Vocab v) {
        String t = norm(texto);
        int[] melhor = {Integer.MAX_VALUE, 0};
        for (Item i : v.suj) for (String s : i.sin) {
            int p = t.indexOf(" " + s + " ");
            if (p >= 0 && (p < melhor[0] || p == melhor[0] && s.length() > melhor[1])) { suj = i; melhor[0] = p; melhor[1] = s.length(); }
        }
        if (suj == null) return;
        String ignorado = null; int tam = 0;
        for (Item i : v.atr) for (String s : i.sin) if (t.contains(" " + s + " ")) {
            if (!suj.attr.contains(i.id)) ignorado = i.nome;
            else if (s.length() > tam) { atr = i; tam = s.length(); }
        }
        if (atr == null && ignorado != null) aviso = "Ainda não aprendi “" + suj.nome + "” com “" + ignorado + "”; fiz só " + suj.nome + ".";
        for (Item i : v.suj) if (i != suj) for (String s : i.sin)
            if (t.contains(" " + s + " ")) aviso = "Só sei desenhar uma coisa por vez: fiz " + suj.nome + ".";
    }
    public String resumo() { return suj.nome + (atr == null ? "" : " · " + atr.nome); }
}
