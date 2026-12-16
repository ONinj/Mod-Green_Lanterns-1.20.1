# New Lanterns: regras do repositório

## Git
- Depois de cada alteração enviada para o branch de trabalho, atualize também a `main` no GitHub
  (`git push origin HEAD:main`, só quando for avanço direto: a `main` precisa ser ancestral do branch).
  Outros desenvolvedores usam os arquivos da `main` e precisam ver tudo em tempo real.
- Nunca force o push na `main`. Se ela tiver envios que o branch não tem, junte-os primeiro e avise o dono.
