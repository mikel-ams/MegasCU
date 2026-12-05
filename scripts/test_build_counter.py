import unittest
from unittest.mock import patch
from build_counter import Counter, next_code, parse_counter, reserve_counter, MAX_CODE


class CounterTest(unittest.TestCase):
    sha = 'a' * 40

    def test_shared_sequence_and_expiry(self):
        dev = next_code(267, 266)
        self.assertEqual(dev, 268)
        self.assertEqual(next_code(dev, 267), 269)
        self.assertEqual(next_code(269, 267), 270)
        self.assertEqual(next_code(270, 290), 291)

    def test_metadata_and_boundaries(self):
        c = parse_counter(f'MegasCU build reservation: 268 internal 0.12.0-dev.268 {self.sha}')
        self.assertEqual(c, Counter(268, 'internal', '0.12.0-dev.268', self.sha))
        for bad in ('', 'random', f'MegasCU build reservation: 0 internal 0.12.0-dev.0 {self.sha}'):
            with self.assertRaises(ValueError): parse_counter(bad)
        with self.assertRaises(ValueError): next_code(MAX_CODE)
        with self.assertRaises(ValueError): next_code(-1)

    @patch('build_counter.read_counter')
    @patch('build_counter.api')
    def test_nonforce_reservation(self, api, read):
        prev = Counter(268, 'internal', '0.12.0-dev.268', self.sha, 'b'*40, 'c'*40)
        new = Counter(269, 'public', '0.12.0-beta.1', self.sha)
        read.side_effect = [prev, Counter(269, 'public', '0.12.0-beta.1', self.sha, 'd'*40, 'c'*40)]
        api.side_effect = [dict(sha='d'*40), {}]
        reserve_counter('owner/repo', prev, new)
        self.assertEqual(api.call_args_list[-1].args[0], 'PATCH')
        self.assertEqual(api.call_args_list[-1].args[2], {'sha':'d'*40, 'force':False})

    @patch('build_counter.read_counter')
    @patch('build_counter.api')
    def test_concurrent_change_fails_closed(self, api, read):
        read.return_value = Counter(269, 'internal', '0.12.0-dev.269', self.sha)
        with self.assertRaises(ValueError): reserve_counter('owner/repo', Counter(268), Counter(269,'public','0.12.0-beta.1',self.sha))
        api.assert_not_called()
