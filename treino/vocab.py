"""Vocabulário: (id em português, frase em inglês p/ o CLIP rotular). Índice 0 = vazio."""
SUJ = [("vazio",""),("gato","a cat"),("cachorro","a dog"),
 ("leao","a lion"),("tigre","a tiger"),("raposa","a fox"),("leopardo","a leopard, cheetah or jaguar"),("lobo","a wolf"),
 ("flor","a flower"),
 ("montanha","rocky mountains"),("praia","a beach and the sea"),("floresta","a forest with trees"),("lago","a lake or river"),
 ("neve","a snowy winter landscape"),("deserto","a sandy desert"),("campo","a green grass field"),("cachoeira","a waterfall")]
ATR = [("vazio",""),("preto","black"),("branco","white"),("cinza","gray"),("laranja","orange"),("marrom","brown"),
 ("vermelho","red"),("amarelo","yellow"),("rosa","pink"),("roxo","purple"),("azul","blue"),
 ("dia","a sunny day with blue sky"),("pordosol","a sunset with orange sky"),("noite","at night under a dark starry sky"),("nublado","a foggy cloudy day")]
S = {n:i for i,(n,_) in enumerate(SUJ)}; A = {n:i for i,(n,_) in enumerate(ATR)}
SELV = ["leao","tigre","raposa","leopardo","lobo"]
PAIS = ["montanha","praia","floresta","lago","neve","deserto","campo","cachoeira"]
CORES = {"gato":["preto","branco","cinza","laranja","marrom"], "cachorro":["preto","branco","cinza","marrom","laranja"],
         "flor":["vermelho","amarelo","rosa","roxo","azul","branco","laranja"]}
CLIMA = ["dia","pordosol","noite","nublado"]
