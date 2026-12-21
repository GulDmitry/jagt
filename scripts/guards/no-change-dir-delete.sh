#!/bin/sh
# reads: the shell command as text on stdin
# exits: 0 2
# Blocks (exit 2) a Bash call that deletes a path under openspec/changes: the only way a change dir leaves is
# `openspec archive <change>`, so an unfolded delta cannot be lost. Any other deletion passes.
exec perl -e '
use strict;
use warnings;
use Text::ParseWords qw(shellwords);
my $cmd = do { local $/; <STDIN> } // "";
$cmd =~ s/<<-?[ \t]*["\x27]?([A-Za-z_][A-Za-z0-9_]*)["\x27]?[^\n]*\n.*?^\1[ \t]*$//msg;

sub scan {
  my ($text, $depth) = @_;
  return 0 if $depth > 5;
  my ($in_changes, $in_change) = (0, 0);
  for my $seg (split /(?:;|&&|\|\||\||\n)/, $text) {
    my @tok;
    { eval { @tok = shellwords($seg); }; }
    next unless @tok;
    while (@tok && ($tok[0] =~ /^(?:sudo|command|exec|nohup|time|then|do|else)$/ || $tok[0] =~ /^[A-Za-z_][A-Za-z0-9_]*=/)) {
      shift @tok;
    }
    next unless @tok;
    my $c = $tok[0];
    $c =~ s{^.*/}{};
    if ($c eq "cd" || $c eq "pushd") {
      my ($t) = grep { !/^-/ } @tok[1 .. $#tok];
      if (defined $t) {
        $t =~ s{/+$}{};
        if ($t =~ m{(?:^|/)openspec/changes$}) { $in_changes = 1; $in_change = 0; }
        elsif ($t =~ m{(?:^|/)openspec/changes/[^/]+$}) { $in_changes = 0; $in_change = 1; }
        else { $in_changes = 0; $in_change = 0; }
      }
      next;
    }
    if (($c eq "sh" || $c eq "bash" || $c eq "zsh") && grep { $_ eq "-c" || /^-[a-z]*c[a-z]*$/ } @tok[1 .. $#tok]) {
      my ($inner) = grep { $_ ne "-c" && !/^-[a-z]+$/ } @tok[1 .. $#tok];
      return 1 if defined $inner && scan($inner, $depth + 1);
      next;
    }
    return 1 if $c eq "eval" && scan(join(" ", @tok[1 .. $#tok]), $depth + 1);
    my @targets;
    if ($c eq "rm" || $c eq "rmdir") {
      @targets = grep { !/^-/ } @tok[1 .. $#tok];
    } elsif ($c eq "git") {
      my @rest = @tok[1 .. $#tok];
      while (@rest && $rest[0] =~ /^-/) {
        my $o = shift @rest;
        shift @rest if $o eq "-C" || $o eq "-c" || $o eq "--git-dir" || $o eq "--work-tree";
      }
      @targets = grep { !/^-/ } @rest[1 .. $#rest] if @rest && $rest[0] eq "rm";
    } elsif ($c eq "find" && grep { $_ eq "-delete" } @tok) {
      @targets = grep { !/^-/ && m{openspec/changes} } @tok[1 .. $#tok];
    }
    for my $t (@targets) {
      (my $p = $t) =~ s{/+$}{};
      if ($p =~ m{(?:^|/)openspec/changes(?:/|$)}
          || ($in_changes && $p !~ m{^/} && $p !~ m{^\.\.(?:/|$)})
          || ($in_change && $p !~ m{^/})) {
        return 1;
      }
    }
  }
  return 0;
}
if (scan($cmd, 0)) {
  print STDERR "Refused: this deletes a path under openspec/changes; a change dir leaves only by `openspec archive <change>`.\n";
  exit 2;
}
exit 0;
'
