package br.com.auralab.vendas.api.dto;

import jakarta.validation.constraints.NotNull;

/** RF0044: decisão explícita, sem retorno automático ao estoque. */
public record RecebimentoTrocaInput(
    @NotNull(message = "Informe se os itens devem retornar ao estoque.") Boolean retornarEstoque) {}
