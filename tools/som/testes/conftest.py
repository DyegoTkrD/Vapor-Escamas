"""Teto de tempo por teste, sem dependência nova: um laço sem fim falha em vez de travar o pytest (revisão do PLAN-0016)."""

import signal

import pytest

TETO = 30  # s; a suíte inteira roda em ~1 s


def _estourou(signum, frame):
    raise TimeoutError("teste passou do teto de tempo (laço sem fim?)")


@pytest.fixture(autouse=True)
def teto_de_tempo():
    anterior = signal.signal(signal.SIGALRM, _estourou)
    signal.alarm(TETO)
    yield
    signal.alarm(0)
    signal.signal(signal.SIGALRM, anterior)
